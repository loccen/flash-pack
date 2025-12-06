package com.flashpack.service;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.flashpack.entity.AppInfo;
import com.flashpack.entity.BuildTask;
import com.flashpack.mapper.AppInfoMapper;
import com.flashpack.mapper.BuildTaskMapper;
import com.flashpack.websocket.BuildLogWebSocketHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Docker 构建服务
 * 
 * 负责调用 Docker 容器执行 APK 构建任务：
 * 1. 准备工作目录（模板 APK、图标、证书）
 * 2. 启动 Docker 容器执行构建脚本
 * 3. 实时推送构建日志
 * 4. 上传构建产物
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DockerBuildService {

    private final KeystoreService keystoreService;
    private final MinioService minioService;
    private final AppInfoMapper appInfoMapper;
    private final BuildTaskMapper buildTaskMapper;
    private final BuildLogWebSocketHandler webSocketHandler;
    private final StringRedisTemplate redisTemplate;

    @Value("${flashpack.docker.builder-image}")
    private String builderImage;

    @Value("${flashpack.docker.workspace}")
    private String workspacePath;

    @Value("${flashpack.docker.timeout-seconds}")
    private int timeoutSeconds;

    private static final String BUILD_QUEUE_KEY = "flashpack:build:queue";
    private static final String TEMPLATE_APK_PATH = "templates/template.apk";

    /**
     * 提交构建任务到队列
     */
    public Long submitBuildTask(AppInfo appInfo) {
        // 创建构建任务记录
        BuildTask task = new BuildTask();
        task.setAppId(appInfo.getId());
        task.setTaskType(BuildTask.TaskType.ANDROID);
        task.setStatus(BuildTask.Status.PENDING);
        task.setProgress(0);
        buildTaskMapper.insert(task);

        // 更新应用状态为构建中
        appInfoMapper.update(null, new LambdaUpdateWrapper<AppInfo>()
                .eq(AppInfo::getId, appInfo.getId())
                .set(AppInfo::getStatus, AppInfo.Status.BUILDING));

        // 推入 Redis 队列
        redisTemplate.opsForList().rightPush(BUILD_QUEUE_KEY, task.getId().toString());
        log.info("构建任务已加入队列: taskId={}, appId={}", task.getId(), appInfo.getId());

        // 异步启动消费
        processNextTask();

        return task.getId();
    }

    /**
     * 处理下一个任务（异步）
     */
    @Async
    public void processNextTask() {
        String taskIdStr = redisTemplate.opsForList().leftPop(BUILD_QUEUE_KEY);
        if (taskIdStr == null) {
            log.debug("队列为空，无任务处理");
            return;
        }

        Long taskId = Long.parseLong(taskIdStr);
        log.info("开始处理构建任务: taskId={}", taskId);

        BuildTask task = buildTaskMapper.selectById(taskId);
        if (task == null) {
            log.warn("构建任务不存在: taskId={}", taskId);
            return;
        }

        AppInfo appInfo = appInfoMapper.selectById(task.getAppId());
        if (appInfo == null) {
            log.warn("应用不存在: appId={}", task.getAppId());
            updateTaskStatus(task, BuildTask.Status.FAILED, "应用不存在");
            return;
        }

        executeBuild(task, appInfo);
    }

    /**
     * 消费构建任务（异步执行）
     */
    @Async
    public void consumeBuildTask() {
        String taskIdStr = redisTemplate.opsForList().leftPop(BUILD_QUEUE_KEY, 5, TimeUnit.SECONDS);
        if (taskIdStr == null) {
            return;
        }

        Long taskId = Long.parseLong(taskIdStr);
        BuildTask task = buildTaskMapper.selectById(taskId);
        if (task == null) {
            log.warn("构建任务不存在: taskId={}", taskId);
            return;
        }

        AppInfo appInfo = appInfoMapper.selectById(task.getAppId());
        if (appInfo == null) {
            log.warn("应用不存在: appId={}", task.getAppId());
            updateTaskStatus(task, BuildTask.Status.FAILED, "应用不存在");
            return;
        }

        executeBuild(task, appInfo);
    }

    /**
     * 执行构建
     */
    public void executeBuild(BuildTask task, AppInfo appInfo) {
        log.info("开始执行构建: taskId={}, appUuid={}", task.getId(), appInfo.getUuid());

        // 更新任务状态并初始化心跳
        LocalDateTime now = LocalDateTime.now();
        task.setStatus(BuildTask.Status.RUNNING);
        task.setStartedAt(now);
        task.setHeartbeatAt(now);
        buildTaskMapper.updateById(task);

        // 发送 WebSocket 消息
        sendLog(appInfo.getUuid(), "[FlashPack] 开始构建 Android APK...");
        sendLog(appInfo.getUuid(), "[FlashPack] 应用: " + appInfo.getName());

        Path workDir = null;
        KeystoreService.KeystoreInfo keystoreInfo = null;

        try {
            // 1. 准备工作目录
            sendLog(appInfo.getUuid(), "[1/5] 准备工作目录...");
            workDir = prepareWorkspace(appInfo);
            updateProgress(task, 10);

            // 2. 获取或创建证书
            sendLog(appInfo.getUuid(), "[2/5] 准备签名证书...");
            keystoreInfo = keystoreService.getOrCreateKeystore(appInfo);
            copyKeystoreToWorkspace(keystoreInfo, workDir);
            updateProgress(task, 20);

            // 3. 下载素材（图标、启动图）
            sendLog(appInfo.getUuid(), "[3/5] 下载应用素材...");
            downloadAssets(appInfo, workDir);
            updateProgress(task, 30);

            // 4. 执行 Docker 构建
            sendLog(appInfo.getUuid(), "[4/5] 启动 Docker 构建容器...");
            executeDockerBuild(appInfo, keystoreInfo, workDir, task);
            updateProgress(task, 80);

            // 5. 上传构建产物
            sendLog(appInfo.getUuid(), "[5/5] 上传构建产物...");
            String apkUrl = uploadBuildArtifact(appInfo, workDir);
            updateProgress(task, 100);

            // 更新应用信息
            appInfoMapper.update(null, new LambdaUpdateWrapper<AppInfo>()
                    .eq(AppInfo::getId, appInfo.getId())
                    .set(AppInfo::getStatus, AppInfo.Status.ACTIVE)
                    .set(AppInfo::getApkDownloadUrl, apkUrl)
                    .set(AppInfo::getBuildCount, appInfo.getBuildCount() + 1)
                    .set(AppInfo::getLastBuildAt, LocalDateTime.now()));

            // 更新任务状态
            task.setStatus(BuildTask.Status.SUCCESS);
            task.setFinishedAt(LocalDateTime.now());
            task.setOutputPath(apkUrl);
            buildTaskMapper.updateById(task);

            sendLog(appInfo.getUuid(), "[FlashPack] ✅ 构建成功!");
            sendLog(appInfo.getUuid(), "[FlashPack] 下载地址: " + apkUrl);

        } catch (Exception e) {
            log.error("构建失败: taskId={}, appUuid={}", task.getId(), appInfo.getUuid(), e);
            updateTaskStatus(task, BuildTask.Status.FAILED, e.getMessage());
            sendLog(appInfo.getUuid(), "[FlashPack] ❌ 构建失败: " + e.getMessage());

            // 恢复应用状态
            appInfoMapper.update(null, new LambdaUpdateWrapper<AppInfo>()
                    .eq(AppInfo::getId, appInfo.getId())
                    .set(AppInfo::getStatus, AppInfo.Status.PENDING));

        } finally {
            // 清理临时文件
            if (workDir != null) {
                cleanupWorkspace(workDir);
            }
            if (keystoreInfo != null) {
                keystoreService.cleanupTempKeystore(keystoreInfo.getKeystorePath());
            }
        }
    }

    /**
     * 准备工作目录
     */
    private Path prepareWorkspace(AppInfo appInfo) {
        String workDirName = appInfo.getUuid() + "_" + IdUtil.fastSimpleUUID();
        Path workDir = Path.of(workspacePath, "build", workDirName);
        FileUtil.mkdir(workDir.toFile());
        FileUtil.mkdir(workDir.resolve("output").toFile());

        // 复制模板 APK
        Path templatePath = Path.of(workspacePath, TEMPLATE_APK_PATH);
        if (!Files.exists(templatePath)) {
            throw new RuntimeException("模板 APK 不存在: " + templatePath);
        }
        FileUtil.copy(templatePath.toFile(), workDir.resolve("template.apk").toFile(), true);

        log.info("工作目录已准备: {}", workDir);
        return workDir;
    }

    /**
     * 复制证书到工作目录
     */
    private void copyKeystoreToWorkspace(KeystoreService.KeystoreInfo keystoreInfo, Path workDir) {
        Path source = Path.of(keystoreInfo.getKeystorePath());
        Path target = workDir.resolve("keystore.jks");
        FileUtil.copy(source.toFile(), target.toFile(), true);
        log.info("证书已复制到工作目录");
    }

    /**
     * 下载素材文件
     */
    private void downloadAssets(AppInfo appInfo, Path workDir) {
        // 下载图标
        if (appInfo.getIconUrl() != null && !appInfo.getIconUrl().isEmpty()) {
            try {
                downloadFile(appInfo.getIconUrl(), workDir.resolve("icon.png"));
                log.info("图标已下载");
            } catch (Exception e) {
                log.warn("下载图标失败: {}", e.getMessage());
            }
        }

        // 下载启动图
        if (appInfo.getSplashUrl() != null && !appInfo.getSplashUrl().isEmpty()) {
            try {
                downloadFile(appInfo.getSplashUrl(), workDir.resolve("splash.png"));
                log.info("启动图已下载");
            } catch (Exception e) {
                log.warn("下载启动图失败: {}", e.getMessage());
            }
        }
    }

    /**
     * 下载文件
     */
    private void downloadFile(String url, Path targetPath) throws Exception {
        try (var inputStream = new URL(url).openStream()) {
            Files.copy(inputStream, targetPath);
        }
    }

    /**
     * 执行 Docker 构建
     */
    private void executeDockerBuild(AppInfo appInfo, KeystoreService.KeystoreInfo keystoreInfo,
            Path workDir, BuildTask task) {
        List<String> command = new ArrayList<>();
        command.add("docker");
        command.add("run");
        command.add("--rm"); // 容器退出后自动删除

        // 挂载工作目录
        command.add("-v");
        command.add(workDir.toAbsolutePath() + ":/workspace");

        // 环境变量
        command.add("-e");
        command.add("APP_UUID=" + appInfo.getUuid());
        command.add("-e");
        command.add("SHARD_PACKAGE_NAME=" + getShardPackageName(appInfo));
        command.add("-e");
        command.add("STORE_PASS=" + keystoreInfo.getStorePassword());
        command.add("-e");
        command.add("KEY_PASS=" + keystoreInfo.getKeyPassword());
        command.add("-e");
        command.add("KEY_ALIAS=" + keystoreInfo.getKeyAlias());

        // 镜像名称
        command.add(builderImage);

        log.info("执行 Docker 命令: {}", String.join(" ", command));

        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);

            Process process = pb.start();
            StringBuilder logBuilder = new StringBuilder();

            // 实时读取并推送日志
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sendLog(appInfo.getUuid(), line);
                    logBuilder.append(line).append("\n");
                    log.debug("Docker: {}", line);
                }
            }

            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new RuntimeException("构建超时");
            }

            int exitCode = process.exitValue();
            if (exitCode != 0) {
                throw new RuntimeException("Docker 构建失败，退出码: " + exitCode);
            }

            // 保存日志
            task.setLogContent(logBuilder.toString());
            buildTaskMapper.updateById(task);

            log.info("Docker 构建完成");

        } catch (Exception e) {
            log.error("Docker 构建执行失败", e);
            throw new RuntimeException("Docker 构建失败: " + e.getMessage(), e);
        }
    }

    /**
     * 获取分片包名
     */
    private String getShardPackageName(AppInfo appInfo) {
        // TODO: 从数据库获取实际分片包名
        return "@flashpack/shard-001";
    }

    /**
     * 上传构建产物
     */
    private String uploadBuildArtifact(AppInfo appInfo, Path workDir) {
        Path apkPath = workDir.resolve("output").resolve(appInfo.getUuid() + ".apk");
        if (!Files.exists(apkPath)) {
            throw new RuntimeException("构建产物不存在: " + apkPath);
        }

        String objectName = "apk/" + appInfo.getUuid() + "/" + System.currentTimeMillis() + ".apk";
        minioService.uploadFile(MinioService.Bucket.APK, objectName, apkPath);

        // 返回下载 URL
        return minioService.getPresignedUrl(MinioService.Bucket.APK, objectName, 86400 * 7); // 7天有效
    }

    /**
     * 发送日志消息
     */
    private void sendLog(String appUuid, String message) {
        webSocketHandler.sendMessage(appUuid, message);
    }

    /**
     * 更新任务进度（同时更新心跳）
     */
    private void updateProgress(BuildTask task, int progress) {
        task.setProgress(progress);
        task.setHeartbeatAt(LocalDateTime.now());
        buildTaskMapper.updateById(task);
    }

    /**
     * 更新任务状态
     */
    private void updateTaskStatus(BuildTask task, String status, String errorMessage) {
        task.setStatus(status);
        task.setErrorMessage(errorMessage);
        task.setFinishedAt(LocalDateTime.now());
        buildTaskMapper.updateById(task);
    }

    /**
     * 清理工作目录
     */
    private void cleanupWorkspace(Path workDir) {
        try {
            FileUtil.del(workDir.toFile());
            log.info("工作目录已清理: {}", workDir);
        } catch (Exception e) {
            log.warn("清理工作目录失败: {}", workDir, e);
        }
    }
}

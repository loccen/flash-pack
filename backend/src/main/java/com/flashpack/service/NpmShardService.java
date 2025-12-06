package com.flashpack.service;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.flashpack.entity.AppConfigShard;
import com.flashpack.entity.AppInfo;
import com.flashpack.mapper.AppConfigShardMapper;
import com.flashpack.mapper.AppInfoMapper;
import com.flashpack.util.AesUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * NPM 分片服务
 * 
 * 实现域名动态配置的 NPM 发布：
 * 1. 分片策略：每 500 个 App 一个 NPM 包
 * 2. 配置聚合：聚合分片下所有 App 的 URL 配置
 * 3. AES 加密：加密配置数据
 * 4. NPM 发布：调用 Docker 容器执行 npm publish
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NpmShardService {

    private final AppConfigShardMapper shardMapper;
    private final AppInfoMapper appInfoMapper;
    private final AesUtil aesUtil;

    @Value("${flashpack.npm.scope}")
    private String npmScope;

    @Value("${flashpack.npm.shard-size}")
    private int shardSize;

    @Value("${flashpack.docker.workspace}")
    private String workspacePath;

    /**
     * 为应用分配分片
     */
    @Transactional
    public AppConfigShard assignShard(AppInfo appInfo) {
        // 查找有空位的分片
        AppConfigShard shard = shardMapper.selectOne(
                new LambdaQueryWrapper<AppConfigShard>()
                        .eq(AppConfigShard::getStatus, AppConfigShard.Status.ACTIVE)
                        .lt(AppConfigShard::getAppCount, AppConfigShard::getMaxAppCount)
                        .orderByAsc(AppConfigShard::getShardId)
                        .last("LIMIT 1"));

        if (shard == null) {
            // 创建新分片
            shard = createNewShard();
        }

        // 更新分片计数
        shardMapper.update(null, new LambdaUpdateWrapper<AppConfigShard>()
                .eq(AppConfigShard::getShardId, shard.getShardId())
                .set(AppConfigShard::getAppCount, shard.getAppCount() + 1));

        // 检查是否已满
        if (shard.getAppCount() + 1 >= shard.getMaxAppCount()) {
            shardMapper.update(null, new LambdaUpdateWrapper<AppConfigShard>()
                    .eq(AppConfigShard::getShardId, shard.getShardId())
                    .set(AppConfigShard::getStatus, AppConfigShard.Status.FULL));
        }

        log.info("应用已分配到分片: appUuid={}, shardId={}", appInfo.getUuid(), shard.getShardId());
        return shard;
    }

    /**
     * 创建新分片
     */
    private AppConfigShard createNewShard() {
        // 获取当前最大分片号
        Long maxId = shardMapper.selectCount(null);
        int shardNumber = maxId.intValue() + 1;

        AppConfigShard shard = new AppConfigShard();
        shard.setNpmPackageName(String.format("%s/shard-%03d", npmScope, shardNumber));
        shard.setAppCount(0);
        shard.setMaxAppCount(shardSize);
        shard.setStatus(AppConfigShard.Status.ACTIVE);
        shard.setPublishVersion("1.0.0");
        shardMapper.insert(shard);

        log.info("创建新分片: {}", shard.getNpmPackageName());
        return shard;
    }

    /**
     * 发布分片配置到 NPM
     */
    public void publishShard(Long shardId) {
        AppConfigShard shard = shardMapper.selectById(shardId);
        if (shard == null) {
            throw new RuntimeException("分片不存在: " + shardId);
        }

        log.info("开始发布分片: {}", shard.getNpmPackageName());

        // 1. 聚合分片下所有 App 的配置
        Map<String, String> configMap = aggregateShardConfig(shardId);

        // 2. 加密配置
        String encryptedPayload = encryptConfig(configMap);

        // 3. 生成 NPM 包
        Path packageDir = generateNpmPackage(shard, encryptedPayload);

        // 4. 发布到 NPM
        publishToNpm(packageDir, shard);

        // 5. 更新分片信息
        updateShardAfterPublish(shard);
    }

    /**
     * 聚合分片配置
     */
    private Map<String, String> aggregateShardConfig(Long shardId) {
        List<AppInfo> apps = appInfoMapper.selectList(
                new LambdaQueryWrapper<AppInfo>()
                        .eq(AppInfo::getShardId, shardId)
                        .eq(AppInfo::getStatus, AppInfo.Status.ACTIVE));

        Map<String, String> configMap = new HashMap<>();
        for (AppInfo app : apps) {
            configMap.put(app.getUuid(), app.getCurrentTargetUrl());
        }

        log.info("聚合配置: shardId={}, appCount={}", shardId, configMap.size());
        return configMap;
    }

    /**
     * 加密配置
     */
    private String encryptConfig(Map<String, String> configMap) {
        String json = JSONUtil.toJsonStr(configMap);
        return aesUtil.encrypt(json);
    }

    /**
     * 生成 NPM 包目录
     */
    private Path generateNpmPackage(AppConfigShard shard, String encryptedPayload) {
        Path packageDir = Path.of(workspacePath, "npm", IdUtil.fastSimpleUUID());
        FileUtil.mkdir(packageDir.toFile());

        try {
            // 生成 package.json
            JSONObject packageJson = new JSONObject();
            packageJson.set("name", shard.getNpmPackageName());
            packageJson.set("version", incrementVersion(shard.getPublishVersion()));
            packageJson.set("description", "FlashPack configuration shard");
            packageJson.set("main", "index.js");
            packageJson.set("license", "MIT");

            Files.writeString(packageDir.resolve("package.json"),
                    packageJson.toStringPretty(), StandardCharsets.UTF_8);

            // 生成 index.js
            String indexJs = """
                    module.exports = {
                        payload: "%s",
                        timestamp: %d
                    };
                    """.formatted(encryptedPayload, System.currentTimeMillis());

            Files.writeString(packageDir.resolve("index.js"), indexJs, StandardCharsets.UTF_8);

            log.info("NPM 包已生成: {}", packageDir);
            return packageDir;

        } catch (Exception e) {
            FileUtil.del(packageDir.toFile());
            throw new RuntimeException("生成 NPM 包失败", e);
        }
    }

    /**
     * 递增版本号
     */
    private String incrementVersion(String version) {
        String[] parts = version.split("\\.");
        int patch = Integer.parseInt(parts[2]) + 1;
        return parts[0] + "." + parts[1] + "." + patch;
    }

    /**
     * 发布到 NPM
     */
    private void publishToNpm(Path packageDir, AppConfigShard shard) {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    "npm", "publish", "--access", "public");
            pb.directory(packageDir.toFile());
            pb.redirectErrorStream(true);

            Process process = pb.start();
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                    log.debug("npm: {}", line);
                }
            }

            boolean finished = process.waitFor(60, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new RuntimeException("NPM 发布超时");
            }

            if (process.exitValue() != 0) {
                throw new RuntimeException("NPM 发布失败: " + output);
            }

            log.info("NPM 发布成功: {}", shard.getNpmPackageName());

        } catch (Exception e) {
            log.error("NPM 发布失败", e);
            throw new RuntimeException("NPM 发布失败", e);
        } finally {
            FileUtil.del(packageDir.toFile());
        }
    }

    /**
     * 更新分片发布信息
     */
    private void updateShardAfterPublish(AppConfigShard shard) {
        shardMapper.update(null, new LambdaUpdateWrapper<AppConfigShard>()
                .eq(AppConfigShard::getShardId, shard.getShardId())
                .set(AppConfigShard::getPublishVersion, incrementVersion(shard.getPublishVersion()))
                .set(AppConfigShard::getLastPublishAt, LocalDateTime.now()));
    }

    /**
     * 更新应用 URL 并触发分片发布
     */
    @Transactional
    public void updateAppUrl(Long appId, String newUrl) {
        AppInfo appInfo = appInfoMapper.selectById(appId);
        if (appInfo == null) {
            throw new RuntimeException("应用不存在");
        }

        // 更新 URL
        appInfoMapper.update(null, new LambdaUpdateWrapper<AppInfo>()
                .eq(AppInfo::getId, appId)
                .set(AppInfo::getCurrentTargetUrl, newUrl));

        // 异步触发分片发布
        if (appInfo.getShardId() != null) {
            // TODO: 使用消息队列异步处理
            publishShard(appInfo.getShardId());
        }

        log.info("应用 URL 已更新: appId={}, newUrl={}", appId, newUrl);
    }
}

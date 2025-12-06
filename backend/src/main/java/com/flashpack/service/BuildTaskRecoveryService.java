package com.flashpack.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.flashpack.entity.AppInfo;
import com.flashpack.entity.BuildTask;
import com.flashpack.mapper.AppInfoMapper;
import com.flashpack.mapper.BuildTaskMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 构建任务恢复服务
 * 
 * 负责在后端启动时恢复未完成的任务，并定期检查超时任务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BuildTaskRecoveryService {

    private final BuildTaskMapper buildTaskMapper;
    private final AppInfoMapper appInfoMapper;
    private final DockerBuildService dockerBuildService;

    // 任务超时时间（分钟）
    private static final int TASK_TIMEOUT_MINUTES = 10;

    // 心跳超时时间（秒）- 如果心跳超过这个时间没更新，认为任务已死
    private static final int HEARTBEAT_TIMEOUT_SECONDS = 60;

    /**
     * 后端启动时恢复未完成的任务
     */
    @PostConstruct
    public void recoverUnfinishedTasks() {
        log.info("=== 开始检查未完成的构建任务 ===");

        // 1. 查找所有 RUNNING 状态的任务（后端重启导致中断）
        List<BuildTask> runningTasks = buildTaskMapper.selectList(
                new LambdaQueryWrapper<BuildTask>()
                        .eq(BuildTask::getStatus, BuildTask.Status.RUNNING));

        for (BuildTask task : runningTasks) {
            log.warn("发现中断的任务: taskId={}, appId={}, 标记为失败", task.getId(), task.getAppId());
            markTaskAsFailed(task, "系统重启导致任务中断，请重新发起构建");
        }

        // 2. 查找所有 PENDING 状态的任务（可能队列丢失）
        List<BuildTask> pendingTasks = buildTaskMapper.selectList(
                new LambdaQueryWrapper<BuildTask>()
                        .eq(BuildTask::getStatus, BuildTask.Status.PENDING)
                        .lt(BuildTask::getCreatedAt, LocalDateTime.now().minusMinutes(5)));

        for (BuildTask task : pendingTasks) {
            log.warn("发现滞留的待处理任务: taskId={}, appId={}, 重新加入队列", task.getId(), task.getAppId());
            resubmitTask(task);
        }

        // 3. 修复 BUILDING 状态但没有对应任务的应用
        List<AppInfo> buildingApps = appInfoMapper.selectList(
                new LambdaQueryWrapper<AppInfo>()
                        .eq(AppInfo::getStatus, AppInfo.Status.BUILDING));

        for (AppInfo app : buildingApps) {
            // 检查是否有正在进行的任务
            Long activeTaskCount = buildTaskMapper.selectCount(
                    new LambdaQueryWrapper<BuildTask>()
                            .eq(BuildTask::getAppId, app.getId())
                            .in(BuildTask::getStatus, BuildTask.Status.PENDING, BuildTask.Status.RUNNING));

            if (activeTaskCount == 0) {
                log.warn("发现无任务的 BUILDING 应用: appId={}, 恢复状态", app.getId());
                appInfoMapper.update(null, new LambdaUpdateWrapper<AppInfo>()
                        .eq(AppInfo::getId, app.getId())
                        .set(AppInfo::getStatus, AppInfo.Status.PENDING));
            }
        }

        log.info("=== 任务恢复检查完成 ===");
    }

    /**
     * 定时检查超时和心跳丢失的任务（每30秒执行一次）
     */
    @Scheduled(fixedRate = 30000)
    public void checkTimeoutTasks() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime timeoutThreshold = now.minusMinutes(TASK_TIMEOUT_MINUTES);
        LocalDateTime heartbeatThreshold = now.minusSeconds(HEARTBEAT_TIMEOUT_SECONDS);

        // 1. 查找心跳超时的任务（任务应该每30秒更新心跳）
        List<BuildTask> heartbeatLostTasks = buildTaskMapper.selectList(
                new LambdaQueryWrapper<BuildTask>()
                        .eq(BuildTask::getStatus, BuildTask.Status.RUNNING)
                        .isNotNull(BuildTask::getHeartbeatAt)
                        .lt(BuildTask::getHeartbeatAt, heartbeatThreshold));

        for (BuildTask task : heartbeatLostTasks) {
            log.warn("发现心跳丢失的任务: taskId={}, appId={}, lastHeartbeat={}",
                    task.getId(), task.getAppId(), task.getHeartbeatAt());
            markTaskAsFailed(task, "构建进程异常终止（心跳丢失）");
        }

        // 2. 查找总超时的任务（无论心跳状态）
        List<BuildTask> timeoutTasks = buildTaskMapper.selectList(
                new LambdaQueryWrapper<BuildTask>()
                        .eq(BuildTask::getStatus, BuildTask.Status.RUNNING)
                        .lt(BuildTask::getStartedAt, timeoutThreshold));

        for (BuildTask task : timeoutTasks) {
            log.warn("发现超时任务: taskId={}, appId={}, startedAt={}",
                    task.getId(), task.getAppId(), task.getStartedAt());
            markTaskAsFailed(task, "构建超时（超过 " + TASK_TIMEOUT_MINUTES + " 分钟）");
        }
    }

    /**
     * 将任务标记为失败
     */
    private void markTaskAsFailed(BuildTask task, String reason) {
        // 更新任务状态
        buildTaskMapper.update(null, new LambdaUpdateWrapper<BuildTask>()
                .eq(BuildTask::getId, task.getId())
                .set(BuildTask::getStatus, BuildTask.Status.FAILED)
                .set(BuildTask::getErrorMessage, reason)
                .set(BuildTask::getFinishedAt, LocalDateTime.now()));

        // 恢复应用状态
        appInfoMapper.update(null, new LambdaUpdateWrapper<AppInfo>()
                .eq(AppInfo::getId, task.getAppId())
                .set(AppInfo::getStatus, AppInfo.Status.PENDING));

        log.info("任务已标记为失败: taskId={}, reason={}", task.getId(), reason);
    }

    /**
     * 重新提交任务
     */
    private void resubmitTask(BuildTask task) {
        AppInfo appInfo = appInfoMapper.selectById(task.getAppId());
        if (appInfo == null) {
            log.warn("应用不存在，跳过任务: taskId={}, appId={}", task.getId(), task.getAppId());
            markTaskAsFailed(task, "应用不存在");
            return;
        }

        // 更新任务创建时间
        buildTaskMapper.update(null, new LambdaUpdateWrapper<BuildTask>()
                .eq(BuildTask::getId, task.getId())
                .set(BuildTask::getCreatedAt, LocalDateTime.now()));

        // 异步执行
        dockerBuildService.processNextTask();
    }
}

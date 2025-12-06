package com.flashpack.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 构建任务实体
 */
@Data
@TableName("build_task")
public class BuildTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 关联应用ID
     */
    private Long appId;

    /**
     * 任务类型: ANDROID-Android构建, IOS-iOS描述文件
     */
    private String taskType;

    /**
     * 状态: PENDING-等待中, RUNNING-执行中, SUCCESS-成功, FAILED-失败
     */
    private String status;

    /**
     * 进度百分比(0-100)
     */
    private Integer progress;

    /**
     * 构建日志
     */
    private String logContent;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 输出文件路径
     */
    private String outputPath;

    /**
     * 开始时间
     */
    private LocalDateTime startedAt;

    /**
     * 完成时间
     */
    private LocalDateTime finishedAt;

    /**
     * 心跳时间（任务运行时每30秒更新一次）
     */
    private LocalDateTime heartbeatAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /**
     * 任务类型枚举
     */
    public static class TaskType {
        public static final String ANDROID = "ANDROID";
        public static final String IOS = "IOS";
    }

    /**
     * 状态枚举
     */
    public static class Status {
        public static final String PENDING = "PENDING";
        public static final String RUNNING = "RUNNING";
        public static final String SUCCESS = "SUCCESS";
        public static final String FAILED = "FAILED";
    }
}

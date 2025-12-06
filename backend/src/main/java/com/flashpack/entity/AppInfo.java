package com.flashpack.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 应用信息实体
 */
@Data
@TableName("app_info")
public class AppInfo {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 应用唯一标识符(UUID)
     */
    private String uuid;

    /**
     * 归属用户ID
     */
    private Long userId;

    /**
     * 应用名称
     */
    private String name;

    /**
     * 应用图标URL
     */
    private String iconUrl;

    /**
     * 启动图URL
     */
    private String splashUrl;

    /**
     * Android包名
     */
    private String packageName;

    /**
     * 当前生效的H5目标地址
     */
    private String currentTargetUrl;

    /**
     * iOS跳板自定义CNAME域名
     */
    private String iosJumpDomain;

    /**
     * 所属配置分片ID
     */
    private Long shardId;

    /**
     * APK下载地址
     */
    private String apkDownloadUrl;

    /**
     * iOS描述文件下载地址
     */
    private String iosConfigUrl;

    /**
     * 状态: PENDING-待构建, BUILDING-构建中, ACTIVE-正常, BANNED-封禁
     */
    private String status;

    /**
     * 构建次数
     */
    private Integer buildCount;

    /**
     * 最后构建时间
     */
    private LocalDateTime lastBuildAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    /**
     * 状态枚举
     */
    public static class Status {
        public static final String PENDING = "PENDING";
        public static final String BUILDING = "BUILDING";
        public static final String ACTIVE = "ACTIVE";
        public static final String BANNED = "BANNED";
    }
}

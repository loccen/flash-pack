package com.flashpack.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 配置分片实体
 */
@Data
@TableName("app_config_shard")
public class AppConfigShard {

    @TableId(value = "shard_id", type = IdType.AUTO)
    private Long shardId;

    /**
     * NPM包名(如@flashpack/shard-001)
     */
    private String npmPackageName;

    /**
     * 当前包内App计数
     */
    private Integer appCount;

    /**
     * 每个分片最大App数量
     */
    private Integer maxAppCount;

    /**
     * 最后发布时间
     */
    private LocalDateTime lastPublishAt;

    /**
     * 当前发布版本号
     */
    private String publishVersion;

    /**
     * 状态: ACTIVE-正常, FULL-已满, DISABLED-禁用
     */
    private String status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    /**
     * 状态枚举
     */
    public static class Status {
        public static final String ACTIVE = "ACTIVE";
        public static final String FULL = "FULL";
        public static final String DISABLED = "DISABLED";
    }
}

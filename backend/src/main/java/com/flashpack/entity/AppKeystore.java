package com.flashpack.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 应用证书存储实体
 */
@Data
@TableName("app_keystore")
public class AppKeystore {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 关联应用ID
     */
    private Long appId;

    /**
     * JKS证书在OSS上的存储路径
     */
    private String ossPath;

    /**
     * 证书库密码(AES加密)
     */
    private String storePassword;

    /**
     * 密钥密码(AES加密)
     */
    private String keyPassword;

    /**
     * 密钥别名(AES加密)
     */
    private String keyAlias;

    /**
     * 证书签名SHA256哈希
     */
    private String signatureHash;

    /**
     * 有效期截止时间
     */
    private LocalDateTime validUntil;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}

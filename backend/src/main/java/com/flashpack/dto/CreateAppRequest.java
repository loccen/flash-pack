package com.flashpack.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 创建应用请求 DTO
 */
@Data
public class CreateAppRequest {

    @NotBlank(message = "应用名称不能为空")
    private String name;

    @NotBlank(message = "目标URL不能为空")
    @Pattern(regexp = "^https?://.*", message = "请输入有效的URL")
    private String targetUrl;

    /**
     * 应用图标 URL
     */
    private String iconUrl;

    /**
     * 启动图 URL
     */
    private String splashUrl;

    /**
     * iOS 跳板自定义域名（可选）
     */
    private String iosJumpDomain;
}

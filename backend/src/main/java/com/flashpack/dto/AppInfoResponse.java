package com.flashpack.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 应用信息响应 DTO
 */
@Data
public class AppInfoResponse {

    private Long id;
    private String uuid;
    private String name;
    private String iconUrl;
    private String splashUrl;
    private String packageName;
    private String currentTargetUrl;
    private String iosJumpDomain;
    private String status;
    private Integer buildCount;
    private String apkDownloadUrl;
    private String iosConfigUrl;
    private LocalDateTime lastBuildAt;
    private LocalDateTime createdAt;
}

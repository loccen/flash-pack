package com.flashpack.controller;

import com.flashpack.dto.ApiResponse;
import com.flashpack.entity.AppInfo;
import com.flashpack.service.AppService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 配置 API（供客户端 App 调用）
 * 
 * 作为 NPM Registry 的兜底方案
 */
@Slf4j
@RestController
@RequestMapping("/api/config")
@RequiredArgsConstructor
public class ConfigController {

    private final AppService appService;

    /**
     * 获取应用配置（兜底 API）
     * 
     * 当客户端无法从 NPM Registry 获取配置时，
     * 尝试直接请求此接口
     */
    @GetMapping("/{uuid}")
    public ApiResponse<Map<String, String>> getConfig(@PathVariable String uuid) {
        log.info("配置请求: uuid={}", uuid);

        AppInfo appInfo = appService.getAppByUuid(uuid);
        if (appInfo == null) {
            return ApiResponse.error(404, "应用不存在");
        }

        if (AppInfo.Status.BANNED.equals(appInfo.getStatus())) {
            return ApiResponse.error(403, "应用已被封禁");
        }

        Map<String, String> config = new HashMap<>();
        config.put("url", appInfo.getCurrentTargetUrl());
        config.put("name", appInfo.getName());

        return ApiResponse.success(config);
    }
}

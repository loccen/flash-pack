package com.flashpack.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.flashpack.dto.ApiResponse;
import com.flashpack.dto.AppInfoResponse;
import com.flashpack.dto.CreateAppRequest;
import com.flashpack.entity.AppInfo;
import com.flashpack.service.AppService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * 应用管理 API
 */
@Slf4j
@RestController
@RequestMapping("/api/apps")
@RequiredArgsConstructor
public class AppController {

    private final AppService appService;

    /**
     * 创建应用
     */
    @PostMapping
    public ApiResponse<AppInfoResponse> createApp(
            @Valid @RequestBody CreateAppRequest request) {
        // TODO: 从 Security Context 获取当前用户 ID
        Long userId = 1L;

        AppInfo appInfo = appService.createApp(userId, request);
        return ApiResponse.success("应用创建成功", appService.toResponse(appInfo));
    }

    /**
     * 获取应用列表
     */
    @GetMapping
    public ApiResponse<Map<String, Object>> listApps(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        // TODO: 从 Security Context 获取当前用户 ID
        Long userId = 1L;

        Page<AppInfo> pageResult = appService.getUserApps(userId, page, size);

        Map<String, Object> data = new HashMap<>();
        data.put("list", appService.toResponseList(pageResult.getRecords()));
        data.put("total", pageResult.getTotal());
        data.put("page", page);
        data.put("size", size);

        return ApiResponse.success(data);
    }

    /**
     * 获取应用详情
     */
    @GetMapping("/{appId}")
    public ApiResponse<AppInfoResponse> getApp(@PathVariable Long appId) {
        AppInfo appInfo = appService.getAppById(appId);
        if (appInfo == null) {
            return ApiResponse.error(404, "应用不存在");
        }
        return ApiResponse.success(appService.toResponse(appInfo));
    }

    /**
     * 更新目标 URL
     */
    @PutMapping("/{appId}/url")
    public ApiResponse<Void> updateUrl(
            @PathVariable Long appId,
            @RequestParam String url) {
        appService.updateTargetUrl(appId, url);
        return ApiResponse.success("URL 更新成功", null);
    }

    /**
     * 触发 Android 构建
     */
    @PostMapping("/{appId}/build/android")
    public ApiResponse<Map<String, Long>> buildAndroid(@PathVariable Long appId) {
        Long taskId = appService.triggerBuild(appId);

        Map<String, Long> data = new HashMap<>();
        data.put("taskId", taskId);

        return ApiResponse.success("构建任务已提交", data);
    }

    /**
     * 生成 iOS 配置
     */
    @PostMapping("/{appId}/build/ios")
    public ApiResponse<Map<String, String>> buildIOS(
            @PathVariable Long appId,
            HttpServletRequest request) {
        String baseUrl = request.getScheme() + "://" + request.getServerName();
        if (request.getServerPort() != 80 && request.getServerPort() != 443) {
            baseUrl += ":" + request.getServerPort();
        }

        String configUrl = appService.generateiOSConfig(appId, baseUrl);

        Map<String, String> data = new HashMap<>();
        data.put("configUrl", configUrl);

        return ApiResponse.success("iOS 配置已生成", data);
    }

    /**
     * 删除应用
     */
    @DeleteMapping("/{appId}")
    public ApiResponse<Void> deleteApp(@PathVariable Long appId) {
        appService.deleteApp(appId);
        return ApiResponse.success("应用已删除", null);
    }
}

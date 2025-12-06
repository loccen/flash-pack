package com.flashpack.controller;

import com.flashpack.entity.AppInfo;
import com.flashpack.service.AppService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

/**
 * iOS 跳板服务 API
 * 
 * 用于 iOS WebClip 的 302 重定向
 */
@Slf4j
@RestController
@RequestMapping("/api/jump")
@RequiredArgsConstructor
public class JumpController {

    private final AppService appService;

    /**
     * 跳板重定向
     * 
     * iOS WebClip 的 URL 指向此接口，
     * 接口返回 302 重定向到真实的目标 URL
     */
    @GetMapping("/{uuid}")
    public void jump(@PathVariable String uuid, HttpServletResponse response) throws IOException {
        log.info("iOS 跳板请求: uuid={}", uuid);

        AppInfo appInfo = appService.getAppByUuid(uuid);
        if (appInfo == null) {
            log.warn("应用不存在: uuid={}", uuid);
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "应用不存在");
            return;
        }

        if (AppInfo.Status.BANNED.equals(appInfo.getStatus())) {
            log.warn("应用已封禁: uuid={}", uuid);
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "应用已被封禁");
            return;
        }

        String targetUrl = appInfo.getCurrentTargetUrl();
        log.info("重定向到: {}", targetUrl);

        response.sendRedirect(targetUrl);
    }
}

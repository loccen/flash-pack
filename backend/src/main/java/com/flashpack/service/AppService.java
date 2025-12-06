package com.flashpack.service;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.flashpack.dto.AppInfoResponse;
import com.flashpack.dto.CreateAppRequest;
import com.flashpack.entity.AppConfigShard;
import com.flashpack.entity.AppInfo;
import com.flashpack.mapper.AppInfoMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 应用管理服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppService {

    private final AppInfoMapper appInfoMapper;
    private final NpmShardService npmShardService;
    private final DockerBuildService dockerBuildService;
    private final iOSConfigService iosConfigService;

    /**
     * 创建应用
     */
    @Transactional
    public AppInfo createApp(Long userId, CreateAppRequest request) {
        // 生成 UUID 和包名
        String uuid = IdUtil.fastSimpleUUID();
        String packageName = "com.flashpack.app." + uuid.substring(0, 8);

        // 创建应用记录
        AppInfo appInfo = new AppInfo();
        appInfo.setUuid(uuid);
        appInfo.setUserId(userId);
        appInfo.setName(request.getName());
        appInfo.setIconUrl(request.getIconUrl());
        appInfo.setSplashUrl(request.getSplashUrl());
        appInfo.setPackageName(packageName);
        appInfo.setCurrentTargetUrl(request.getTargetUrl());
        appInfo.setIosJumpDomain(request.getIosJumpDomain());
        appInfo.setStatus(AppInfo.Status.PENDING);
        appInfo.setBuildCount(0);

        // 分配配置分片
        AppConfigShard shard = npmShardService.assignShard(appInfo);
        appInfo.setShardId(shard.getShardId());

        appInfoMapper.insert(appInfo);
        log.info("应用创建成功: uuid={}, name={}", uuid, request.getName());

        return appInfo;
    }

    /**
     * 获取应用详情
     */
    public AppInfo getAppById(Long appId) {
        return appInfoMapper.selectById(appId);
    }

    /**
     * 根据 UUID 获取应用
     */
    public AppInfo getAppByUuid(String uuid) {
        return appInfoMapper.selectOne(
                new LambdaQueryWrapper<AppInfo>().eq(AppInfo::getUuid, uuid));
    }

    /**
     * 获取用户的应用列表
     */
    public Page<AppInfo> getUserApps(Long userId, int page, int size) {
        return appInfoMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<AppInfo>()
                        .eq(AppInfo::getUserId, userId)
                        .orderByDesc(AppInfo::getCreatedAt));
    }

    /**
     * 更新应用目标 URL
     */
    @Transactional
    public void updateTargetUrl(Long appId, String newUrl) {
        npmShardService.updateAppUrl(appId, newUrl);
    }

    /**
     * 触发构建
     */
    public Long triggerBuild(Long appId) {
        AppInfo appInfo = appInfoMapper.selectById(appId);
        if (appInfo == null) {
            throw new RuntimeException("应用不存在");
        }

        if (AppInfo.Status.BUILDING.equals(appInfo.getStatus())) {
            throw new RuntimeException("应用正在构建中");
        }

        return dockerBuildService.submitBuildTask(appInfo);
    }

    /**
     * 生成 iOS 配置
     */
    public String generateiOSConfig(Long appId, String baseUrl) {
        AppInfo appInfo = appInfoMapper.selectById(appId);
        if (appInfo == null) {
            throw new RuntimeException("应用不存在");
        }

        String configUrl = iosConfigService.generateMobileConfig(appInfo, baseUrl);

        // 更新应用信息
        appInfo.setIosConfigUrl(configUrl);
        appInfoMapper.updateById(appInfo);

        return configUrl;
    }

    /**
     * 删除应用
     */
    @Transactional
    public void deleteApp(Long appId) {
        AppInfo appInfo = appInfoMapper.selectById(appId);
        if (appInfo == null) {
            return;
        }

        if (AppInfo.Status.BUILDING.equals(appInfo.getStatus())) {
            throw new RuntimeException("应用正在构建中，无法删除");
        }

        appInfoMapper.deleteById(appId);
        log.info("应用已删除: appId={}", appId);
    }

    /**
     * 转换为响应 DTO
     */
    public AppInfoResponse toResponse(AppInfo appInfo) {
        AppInfoResponse response = new AppInfoResponse();
        BeanUtil.copyProperties(appInfo, response);
        return response;
    }

    /**
     * 批量转换为响应 DTO
     */
    public List<AppInfoResponse> toResponseList(List<AppInfo> appInfoList) {
        return appInfoList.stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }
}

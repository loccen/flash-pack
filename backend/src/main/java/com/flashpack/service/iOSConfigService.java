package com.flashpack.service;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import com.flashpack.entity.AppInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * iOS 配置服务
 * 
 * 负责生成 iOS WebClip (.mobileconfig) 描述文件：
 * 1. 生成 XML 配置文件
 * 2. 使用 OpenSSL 进行签名
 * 3. 上传到 OSS
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class iOSConfigService {

    private final MinioService minioService;

    @Value("${flashpack.docker.workspace}")
    private String workspacePath;

    @Value("${server.port:8080}")
    private int serverPort;

    /**
     * 生成 iOS WebClip 配置文件
     */
    public String generateMobileConfig(AppInfo appInfo, String baseUrl) {
        log.info("生成 iOS 配置文件: appUuid={}", appInfo.getUuid());

        Path tempDir = Path.of(workspacePath, "ios", IdUtil.fastSimpleUUID());
        FileUtil.mkdir(tempDir.toFile());

        try {
            // 1. 生成 XML 配置
            String xml = generateConfigXml(appInfo, baseUrl);
            Path xmlPath = tempDir.resolve("config.mobileconfig");
            Files.writeString(xmlPath, xml, StandardCharsets.UTF_8);
            log.info("XML 配置已生成: {}", xmlPath);

            // 2. 签名配置文件（可选，需要有效的 SSL 证书）
            // Path signedPath = signMobileConfig(xmlPath, tempDir);

            // 3. 上传到 OSS
            String objectName = "ios/" + appInfo.getUuid() + "/config.mobileconfig";
            minioService.uploadFile(MinioService.Bucket.ICON, objectName, xmlPath);

            // 4. 生成下载 URL
            String downloadUrl = minioService.getPresignedUrl(MinioService.Bucket.ICON, objectName, 86400 * 30);
            log.info("iOS 配置文件已上传: {}", downloadUrl);

            return downloadUrl;

        } catch (Exception e) {
            log.error("生成 iOS 配置文件失败: appUuid={}", appInfo.getUuid(), e);
            throw new RuntimeException("生成 iOS 配置文件失败", e);
        } finally {
            // 清理临时文件
            FileUtil.del(tempDir.toFile());
        }
    }

    /**
     * 生成 mobileconfig XML 内容
     */
    private String generateConfigXml(AppInfo appInfo, String baseUrl) {
        // 使用跳板 URL 而不是直接链接
        String jumpUrl = buildJumpUrl(appInfo, baseUrl);

        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
                <plist version="1.0">
                <dict>
                    <key>PayloadContent</key>
                    <array>
                        <dict>
                            <key>FullScreen</key>
                            <true/>
                            <key>Icon</key>
                            <data>%s</data>
                            <key>IsRemovable</key>
                            <true/>
                            <key>Label</key>
                            <string>%s</string>
                            <key>PayloadDescription</key>
                            <string>Create a Web Clip for %s</string>
                            <key>PayloadDisplayName</key>
                            <string>%s</string>
                            <key>PayloadIdentifier</key>
                            <string>com.flashpack.webclip.%s</string>
                            <key>PayloadType</key>
                            <string>com.apple.webClip.managed</string>
                            <key>PayloadUUID</key>
                            <string>%s</string>
                            <key>PayloadVersion</key>
                            <integer>1</integer>
                            <key>Precomposed</key>
                            <true/>
                            <key>URL</key>
                            <string>%s</string>
                        </dict>
                    </array>
                    <key>PayloadDescription</key>
                    <string>Install %s Web App on your device</string>
                    <key>PayloadDisplayName</key>
                    <string>%s</string>
                    <key>PayloadIdentifier</key>
                    <string>com.flashpack.profile.%s</string>
                    <key>PayloadOrganization</key>
                    <string>FlashPack</string>
                    <key>PayloadRemovalDisallowed</key>
                    <false/>
                    <key>PayloadType</key>
                    <string>Configuration</string>
                    <key>PayloadUUID</key>
                    <string>%s</string>
                    <key>PayloadVersion</key>
                    <integer>1</integer>
                </dict>
                </plist>
                """.formatted(
                getIconBase64(appInfo), // Icon data
                appInfo.getName(), // Label
                appInfo.getName(), // PayloadDescription
                appInfo.getName(), // PayloadDisplayName
                appInfo.getUuid(), // PayloadIdentifier
                IdUtil.randomUUID(), // WebClip PayloadUUID
                jumpUrl, // URL (跳板地址)
                appInfo.getName(), // Profile PayloadDescription
                appInfo.getName(), // Profile PayloadDisplayName
                appInfo.getUuid(), // Profile PayloadIdentifier
                IdUtil.randomUUID() // Profile PayloadUUID
        );
    }

    /**
     * 构建跳板 URL
     */
    private String buildJumpUrl(AppInfo appInfo, String baseUrl) {
        // 如果用户设置了自定义域名，使用自定义域名
        if (appInfo.getIosJumpDomain() != null && !appInfo.getIosJumpDomain().isEmpty()) {
            return "http://" + appInfo.getIosJumpDomain() + "/jump/" + appInfo.getUuid();
        }
        // 否则使用平台的跳板服务
        return baseUrl + "/api/jump/" + appInfo.getUuid();
    }

    /**
     * 获取图标的 Base64 编码
     */
    private String getIconBase64(AppInfo appInfo) {
        // TODO: 实现图标下载并转换为 Base64
        // 这里返回一个简单的占位符
        return "";
    }

    /**
     * 使用 OpenSSL 签名配置文件
     */
    private Path signMobileConfig(Path unsignedPath, Path tempDir) throws Exception {
        Path signedPath = tempDir.resolve("config.signed.mobileconfig");

        // 需要准备签名证书和私钥
        // openssl smime -sign -signer cert.pem -inkey key.pem \
        // -in unsigned.mobileconfig -out signed.mobileconfig \
        // -outform der -nodetach

        ProcessBuilder pb = new ProcessBuilder(
                "openssl", "smime", "-sign",
                "-signer", "/path/to/cert.pem",
                "-inkey", "/path/to/key.pem",
                "-in", unsignedPath.toString(),
                "-out", signedPath.toString(),
                "-outform", "der",
                "-nodetach");
        pb.redirectErrorStream(true);

        Process process = pb.start();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                log.debug("openssl: {}", line);
            }
        }

        boolean finished = process.waitFor(30, TimeUnit.SECONDS);
        if (!finished || process.exitValue() != 0) {
            log.warn("OpenSSL 签名失败，使用未签名版本");
            return unsignedPath;
        }

        log.info("配置文件已签名: {}", signedPath);
        return signedPath;
    }
}

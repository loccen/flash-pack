package com.flashpack.service;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.flashpack.entity.AppInfo;
import com.flashpack.entity.AppKeystore;
import com.flashpack.mapper.AppKeystoreMapper;
import com.flashpack.util.AesUtil;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * 证书管理服务
 * 
 * 实现"一应用一证书"策略：
 * - 首次构建：生成新的 RSA 证书
 * - 更新构建：复用已有证书确保签名一致
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KeystoreService {

    private final AppKeystoreMapper keystoreMapper;
    private final AesUtil aesUtil;
    private final MinioService minioService;

    @Value("${flashpack.docker.workspace}")
    private String workspacePath;

    /**
     * 证书信息封装
     */
    @Data
    public static class KeystoreInfo {
        private String keystorePath; // 本地证书文件路径
        private String storePassword; // 证书库密码(明文)
        private String keyPassword; // 密钥密码(明文)
        private String keyAlias; // 密钥别名
        private String signatureHash; // 签名哈希
        private boolean isNew; // 是否新生成
    }

    /**
     * 获取或创建应用证书
     * 
     * @param appInfo 应用信息
     * @return 证书信息
     */
    public KeystoreInfo getOrCreateKeystore(AppInfo appInfo) {
        log.info("获取应用证书: appId={}, uuid={}", appInfo.getId(), appInfo.getUuid());

        // 查询是否已有证书
        AppKeystore existing = keystoreMapper.selectOne(
                new LambdaQueryWrapper<AppKeystore>()
                        .eq(AppKeystore::getAppId, appInfo.getId()));

        if (existing != null) {
            log.info("复用已有证书: appId={}", appInfo.getId());
            return downloadExistingKeystore(existing);
        }

        log.info("首次构建，生成新证书: appId={}", appInfo.getId());
        return generateNewKeystore(appInfo);
    }

    /**
     * 生成新的 RSA 证书
     */
    private KeystoreInfo generateNewKeystore(AppInfo appInfo) {
        // 生成随机密码和别名
        String storePassword = RandomUtil.randomString(16);
        String keyPassword = RandomUtil.randomString(16);
        String keyAlias = "flashpack_" + appInfo.getUuid().replace("-", "").substring(0, 8);

        // 创建临时目录
        Path tempDir = Path.of(workspacePath, "keystore", appInfo.getUuid());
        FileUtil.mkdir(tempDir.toFile());

        Path keystorePath = tempDir.resolve("keystore.jks");

        try {
            // 调用 keytool 生成证书（使用 PKCS12 格式以确保跨平台兼容）
            ProcessBuilder pb = new ProcessBuilder(
                    "keytool", "-genkeypair",
                    "-storetype", "PKCS12",
                    "-keystore", keystorePath.toString(),
                    "-storepass", storePassword,
                    "-keypass", keyPassword,
                    "-alias", keyAlias,
                    "-keyalg", "RSA",
                    "-keysize", "2048",
                    "-validity", "10950", // 30年有效期
                    "-dname", "CN=FlashPack,OU=App,O=FlashPack,L=Beijing,ST=Beijing,C=CN");
            pb.redirectErrorStream(true);

            Process process = pb.start();
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                    log.debug("keytool: {}", line);
                }
            }

            boolean finished = process.waitFor(30, TimeUnit.SECONDS);
            if (!finished || process.exitValue() != 0) {
                throw new RuntimeException("keytool 执行失败: " + output);
            }

            log.info("证书生成成功: {}", keystorePath);

            // 获取证书签名哈希
            String signatureHash = getSignatureHash(keystorePath, storePassword, keyAlias);

            // 上传到 OSS
            String ossPath = "keystore/" + appInfo.getUuid() + "/keystore.jks";
            minioService.uploadFile(MinioService.Bucket.KEYSTORE, ossPath, keystorePath);
            log.info("证书已上传到 OSS: {}", ossPath);

            // 保存到数据库（加密存储密码）
            AppKeystore keystore = new AppKeystore();
            keystore.setAppId(appInfo.getId());
            keystore.setOssPath(ossPath);
            keystore.setStorePassword(aesUtil.encrypt(storePassword));
            keystore.setKeyPassword(aesUtil.encrypt(keyPassword));
            keystore.setKeyAlias(aesUtil.encrypt(keyAlias));
            keystore.setSignatureHash(signatureHash);
            keystore.setValidUntil(LocalDateTime.now().plusYears(30));
            keystoreMapper.insert(keystore);
            log.info("证书信息已保存到数据库");

            // 返回证书信息
            KeystoreInfo info = new KeystoreInfo();
            info.setKeystorePath(keystorePath.toString());
            info.setStorePassword(storePassword);
            info.setKeyPassword(keyPassword);
            info.setKeyAlias(keyAlias);
            info.setSignatureHash(signatureHash);
            info.setNew(true);
            return info;

        } catch (Exception e) {
            log.error("生成证书失败: appId={}", appInfo.getId(), e);
            throw new RuntimeException("生成证书失败", e);
        }
    }

    /**
     * 下载已有证书
     */
    private KeystoreInfo downloadExistingKeystore(AppKeystore keystore) {
        // 创建临时目录
        String tempId = IdUtil.fastSimpleUUID();
        Path tempDir = Path.of(workspacePath, "keystore", tempId);
        FileUtil.mkdir(tempDir.toFile());

        Path keystorePath = tempDir.resolve("keystore.jks");

        try {
            // 从 OSS 下载证书
            minioService.downloadFile(MinioService.Bucket.KEYSTORE, keystore.getOssPath(), keystorePath);
            log.info("证书已从 OSS 下载: {}", keystorePath);

            // 解密密码
            KeystoreInfo info = new KeystoreInfo();
            info.setKeystorePath(keystorePath.toString());
            info.setStorePassword(aesUtil.decrypt(keystore.getStorePassword()));
            info.setKeyPassword(aesUtil.decrypt(keystore.getKeyPassword()));
            info.setKeyAlias(aesUtil.decrypt(keystore.getKeyAlias()));
            info.setSignatureHash(keystore.getSignatureHash());
            info.setNew(false);
            return info;

        } catch (Exception e) {
            log.error("下载证书失败: appId={}", keystore.getAppId(), e);
            throw new RuntimeException("下载证书失败", e);
        }
    }

    /**
     * 获取证书签名 SHA256 哈希
     */
    private String getSignatureHash(Path keystorePath, String storePassword, String alias) {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    "keytool", "-list",
                    "-keystore", keystorePath.toString(),
                    "-storepass", storePassword,
                    "-alias", alias,
                    "-v");
            pb.redirectErrorStream(true);

            Process process = pb.start();
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                    // 查找 SHA256 指纹
                    if (line.contains("SHA256:") || line.contains("SHA-256:")) {
                        String hash = line.replaceAll(".*SHA-?256:\\s*", "").trim();
                        return hash;
                    }
                }
            }

            process.waitFor(10, TimeUnit.SECONDS);
            log.warn("未找到 SHA256 哈希，完整输出: {}", output);
            return null;

        } catch (Exception e) {
            log.error("获取签名哈希失败", e);
            return null;
        }
    }

    /**
     * 清理临时证书文件
     */
    public void cleanupTempKeystore(String keystorePath) {
        try {
            Path path = Path.of(keystorePath);
            if (Files.exists(path)) {
                FileUtil.del(path.getParent().toFile());
                log.info("已清理临时证书目录: {}", path.getParent());
            }
        } catch (Exception e) {
            log.warn("清理临时证书失败: {}", keystorePath, e);
        }
    }
}

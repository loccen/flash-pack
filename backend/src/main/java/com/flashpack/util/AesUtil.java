package com.flashpack.util;

import cn.hutool.crypto.SecureUtil;
import cn.hutool.crypto.symmetric.AES;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * AES 加解密工具类
 */
@Component
public class AesUtil {

    private final AES aes;

    public AesUtil(@Value("${flashpack.aes-secret}") String secret) {
        // 使用 MD5 将密钥转换为 16 字节
        byte[] key = SecureUtil.md5().digest(secret.getBytes(StandardCharsets.UTF_8));
        this.aes = SecureUtil.aes(key);
    }

    /**
     * 加密字符串
     */
    public String encrypt(String plainText) {
        if (plainText == null) {
            return null;
        }
        byte[] encrypted = aes.encrypt(plainText.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(encrypted);
    }

    /**
     * 解密字符串
     */
    public String decrypt(String encryptedText) {
        if (encryptedText == null) {
            return null;
        }
        byte[] decoded = Base64.getDecoder().decode(encryptedText);
        byte[] decrypted = aes.decrypt(decoded);
        return new String(decrypted, StandardCharsets.UTF_8);
    }
}

package com.flashpack.service;

import io.minio.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * MinIO 对象存储服务
 */
@Slf4j
@Service
public class MinioService {

    @Value("${minio.endpoint}")
    private String endpoint;

    @Value("${minio.access-key}")
    private String accessKey;

    @Value("${minio.secret-key}")
    private String secretKey;

    @Value("${minio.bucket.keystore}")
    private String keystoreBucket;

    @Value("${minio.bucket.apk}")
    private String apkBucket;

    @Value("${minio.bucket.icon}")
    private String iconBucket;

    private MinioClient minioClient;

    /**
     * 存储桶枚举
     */
    public static class Bucket {
        public static final String KEYSTORE = "keystore";
        public static final String APK = "apk";
        public static final String ICON = "icon";
    }

    @PostConstruct
    public void init() {
        this.minioClient = MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();

        // 确保存储桶存在
        ensureBucketExists(keystoreBucket);
        ensureBucketExists(apkBucket);
        ensureBucketExists(iconBucket);

        log.info("MinIO 客户端初始化完成: {}", endpoint);
    }

    /**
     * 确保存储桶存在
     */
    private void ensureBucketExists(String bucketName) {
        try {
            boolean exists = minioClient.bucketExists(
                    BucketExistsArgs.builder().bucket(bucketName).build());
            if (!exists) {
                minioClient.makeBucket(
                        MakeBucketArgs.builder().bucket(bucketName).build());
                log.info("创建存储桶: {}", bucketName);
            }
        } catch (Exception e) {
            log.error("检查/创建存储桶失败: {}", bucketName, e);
        }
    }

    /**
     * 根据类型获取存储桶名称
     */
    private String getBucketName(String bucketType) {
        return switch (bucketType) {
            case Bucket.KEYSTORE -> keystoreBucket;
            case Bucket.APK -> apkBucket;
            case Bucket.ICON -> iconBucket;
            default -> throw new IllegalArgumentException("未知的存储桶类型: " + bucketType);
        };
    }

    /**
     * 上传文件
     */
    public void uploadFile(String bucketType, String objectName, Path filePath) {
        String bucketName = getBucketName(bucketType);
        try {
            minioClient.uploadObject(
                    UploadObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .filename(filePath.toString())
                            .build());
            log.info("文件已上传: bucket={}, object={}", bucketName, objectName);
        } catch (Exception e) {
            log.error("上传文件失败: bucket={}, object={}", bucketName, objectName, e);
            throw new RuntimeException("上传文件失败", e);
        }
    }

    /**
     * 上传文件流
     */
    public void uploadStream(String bucketType, String objectName, InputStream stream, long size, String contentType) {
        String bucketName = getBucketName(bucketType);
        try {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .stream(stream, size, -1)
                            .contentType(contentType)
                            .build());
            log.info("文件流已上传: bucket={}, object={}", bucketName, objectName);
        } catch (Exception e) {
            log.error("上传文件流失败: bucket={}, object={}", bucketName, objectName, e);
            throw new RuntimeException("上传文件流失败", e);
        }
    }

    /**
     * 下载文件
     */
    public void downloadFile(String bucketType, String objectName, Path targetPath) {
        String bucketName = getBucketName(bucketType);
        try {
            minioClient.downloadObject(
                    DownloadObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .filename(targetPath.toString())
                            .build());
            log.info("文件已下载: bucket={}, object={} -> {}", bucketName, objectName, targetPath);
        } catch (Exception e) {
            log.error("下载文件失败: bucket={}, object={}", bucketName, objectName, e);
            throw new RuntimeException("下载文件失败", e);
        }
    }

    /**
     * 获取对象输入流
     */
    public InputStream getObject(String bucketType, String objectName) {
        String bucketName = getBucketName(bucketType);
        try {
            return minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .build());
        } catch (Exception e) {
            log.error("获取对象失败: bucket={}, object={}", bucketName, objectName, e);
            throw new RuntimeException("获取对象失败", e);
        }
    }

    /**
     * 生成预签名下载 URL
     */
    public String getPresignedUrl(String bucketType, String objectName, int expirySeconds) {
        String bucketName = getBucketName(bucketType);
        try {
            return minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .expiry(expirySeconds)
                            .method(io.minio.http.Method.GET)
                            .build());
        } catch (Exception e) {
            log.error("生成预签名URL失败: bucket={}, object={}", bucketName, objectName, e);
            throw new RuntimeException("生成预签名URL失败", e);
        }
    }

    /**
     * 删除文件
     */
    public void deleteFile(String bucketType, String objectName) {
        String bucketName = getBucketName(bucketType);
        try {
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .build());
            log.info("文件已删除: bucket={}, object={}", bucketName, objectName);
        } catch (Exception e) {
            log.error("删除文件失败: bucket={}, object={}", bucketName, objectName, e);
            throw new RuntimeException("删除文件失败", e);
        }
    }

    /**
     * 检查文件是否存在
     */
    public boolean exists(String bucketType, String objectName) {
        String bucketName = getBucketName(bucketType);
        try {
            minioClient.statObject(
                    StatObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .build());
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}

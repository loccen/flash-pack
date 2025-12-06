package com.flashpack.controller;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import com.flashpack.dto.ApiResponse;
import com.flashpack.service.MinioService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * 文件上传 API
 */
@Slf4j
@RestController
@RequestMapping("/api/upload")
@RequiredArgsConstructor
public class UploadController {

    private final MinioService minioService;

    /**
     * 上传文件
     */
    @PostMapping
    public ApiResponse<Map<String, String>> upload(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return ApiResponse.error(400, "请选择要上传的文件");
        }

        try {
            // 生成唯一文件名
            String originalFilename = file.getOriginalFilename();
            String extension = FileUtil.extName(originalFilename);
            String objectName = IdUtil.fastSimpleUUID() + "." + extension;

            // 上传到 MinIO
            InputStream inputStream = file.getInputStream();
            minioService.uploadStream(
                    MinioService.Bucket.ICON,
                    objectName,
                    inputStream,
                    file.getSize(),
                    file.getContentType());

            // 生成访问 URL（有效期 7 天）
            String url = minioService.getPresignedUrl(MinioService.Bucket.ICON, objectName, 7 * 24 * 3600);

            Map<String, String> data = new HashMap<>();
            data.put("url", url);
            data.put("name", originalFilename);

            log.info("文件上传成功: {} -> {}", originalFilename, objectName);
            return ApiResponse.success(data);

        } catch (Exception e) {
            log.error("文件上传失败", e);
            return ApiResponse.error(500, "文件上传失败: " + e.getMessage());
        }
    }
}

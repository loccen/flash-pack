package com.flashpack;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * FlashPack 应用程序入口
 * 
 * H5 一键封装为 Android APK 和 iOS WebClip 的 SaaS 平台
 */
@SpringBootApplication
@EnableScheduling
public class FlashPackApplication {

    public static void main(String[] args) {
        SpringApplication.run(FlashPackApplication.class, args);
    }
}

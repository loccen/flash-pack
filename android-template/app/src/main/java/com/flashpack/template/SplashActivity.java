package com.flashpack.template;

import android.animation.ObjectAnimator;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

/**
 * FlashPack 启动页
 * 
 * 核心功能：
 * 1. 伪装加载动画 - 给用户"原生应用正在加载资源"的错觉
 * 2. 配置拉取 - 从 NPM Registry 获取目标 URL
 * 3. 签名自检 - 防止 APK 被篡改或重签
 * 4. WebView 跳转 - 加载目标 H5 页面
 */
public class SplashActivity extends AppCompatActivity {

    private static final String TAG = "FlashPack";

    // NPM Registry URL (使用淘宝镜像源)
    private static final String NPM_REGISTRY = "https://registry.npmmirror.com";

    // FlashPack 官方 API 兜底
    private static final String FALLBACK_API = "https://api.flashpack.com/config";

    // AES 解密密钥 (与服务端保持一致)
    private static final String AES_KEY = "FlashPack2024Key";

    // 期望的签名哈希 (构建时注入)
    private static final String EXPECTED_SIGNATURE_HASH = ""; // 由构建脚本填充

    private ProgressBar progressBar;
    private TextView statusText;
    private TextView percentText;

    private String appUuid;
    private String shardPackageName;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        // 初始化视图
        progressBar = findViewById(R.id.progressBar);
        statusText = findViewById(R.id.statusText);
        percentText = findViewById(R.id.percentText);

        // 加载配置
        loadLocalConfig();

        // 启动加载流程
        startLoading();
    }

    /**
     * 从 assets/config.json 加载本地配置
     */
    private void loadLocalConfig() {
        try {
            InputStream is = getAssets().open("config.json");
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            reader.close();

            JSONObject config = new JSONObject(sb.toString());
            appUuid = config.getString("app_uuid");
            shardPackageName = config.getString("shard_package_name");

            Log.d(TAG, "本地配置加载成功: uuid=" + appUuid + ", shard=" + shardPackageName);

        } catch (Exception e) {
            Log.e(TAG, "加载本地配置失败", e);
            showError("配置加载失败");
        }
    }

    /**
     * 启动加载流程
     */
    private void startLoading() {
        // 1. 伪装加载动画
        animateProgress(0, 20, 500, "正在初始化...");

        executor.execute(() -> {
            try {
                // 2. 签名自检
                mainHandler.post(() -> updateStatus("正在验证应用完整性...", 20));
                if (!verifySignature()) {
                    mainHandler.post(() -> showError("应用完整性验证失败"));
                    return;
                }
                Thread.sleep(300);
                mainHandler.post(() -> animateProgress(20, 40, 300, "验证通过"));

                // 3. 从 NPM 获取配置
                mainHandler.post(() -> updateStatus("正在获取配置...", 40));
                String targetUrl = fetchConfigFromNpm();
                Thread.sleep(200);

                if (targetUrl == null) {
                    // 4. 尝试兜底 API
                    mainHandler.post(() -> updateStatus("正在连接服务器...", 60));
                    targetUrl = fetchConfigFromFallback();
                }

                if (targetUrl == null) {
                    mainHandler.post(() -> showError("无法获取配置"));
                    return;
                }

                mainHandler.post(() -> animateProgress(60, 90, 400, "配置加载完成"));
                Thread.sleep(400);

                // 5. 跳转到 WebView
                final String url = targetUrl;
                mainHandler.post(() -> {
                    animateProgress(90, 100, 200, "正在启动...");
                    new Handler().postDelayed(() -> launchWebView(url), 300);
                });

            } catch (Exception e) {
                Log.e(TAG, "加载失败", e);
                mainHandler.post(() -> showError("加载失败: " + e.getMessage()));
            }
        });
    }

    /**
     * 验证 APK 签名
     */
    private boolean verifySignature() {
        if (EXPECTED_SIGNATURE_HASH.isEmpty()) {
            Log.w(TAG, "未设置期望签名，跳过验证");
            return true;
        }

        try {
            PackageInfo packageInfo = getPackageManager().getPackageInfo(
                    getPackageName(), PackageManager.GET_SIGNATURES);

            for (Signature signature : packageInfo.signatures) {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                md.update(signature.toByteArray());
                String hash = bytesToHex(md.digest());

                if (EXPECTED_SIGNATURE_HASH.equalsIgnoreCase(hash)) {
                    Log.d(TAG, "签名验证通过");
                    return true;
                }

                Log.w(TAG, "签名不匹配: 期望=" + EXPECTED_SIGNATURE_HASH + ", 实际=" + hash);
            }

            return false;

        } catch (Exception e) {
            Log.e(TAG, "验证签名失败", e);
            return false;
        }
    }

    /**
     * 从 NPM Registry 获取配置
     */
    private String fetchConfigFromNpm() {
        try {
            String url = NPM_REGISTRY + "/" + shardPackageName + "/latest";
            Log.d(TAG, "请求 NPM: " + url);

            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setRequestProperty("Accept", "application/json");

            if (conn.getResponseCode() != 200) {
                Log.w(TAG, "NPM 请求失败: " + conn.getResponseCode());
                return null;
            }

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            reader.close();

            // 解析 NPM 包信息
            JSONObject npmPackage = new JSONObject(sb.toString());

            // 获取 main 文件内容中的 payload
            // 实际实现需要根据 NPM 包结构调整
            String payload = extractPayload(npmPackage);

            // AES 解密
            return decryptPayload(payload);

        } catch (Exception e) {
            Log.e(TAG, "NPM 请求失败", e);
            return null;
        }
    }

    /**
     * 从 NPM 包中提取加密 payload
     */
    private String extractPayload(JSONObject npmPackage) throws Exception {
        // NPM 包的 dist.tarball 包含实际代码
        // 这里简化处理，实际需要解析 tarball

        // 尝试从 unpkg CDN 获取
        String version = npmPackage.optString("version", "latest");
        String cdnUrl = "https://unpkg.com/" + shardPackageName + "@" + version + "/index.js";

        HttpURLConnection conn = (HttpURLConnection) new URL(cdnUrl).openConnection();
        conn.setConnectTimeout(3000);
        conn.setReadTimeout(3000);

        if (conn.getResponseCode() != 200) {
            throw new Exception("CDN 请求失败");
        }

        BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream()));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line);
        }
        reader.close();

        // 解析 module.exports = { payload: "xxx", ... }
        String content = sb.toString();
        int start = content.indexOf("payload: \"") + 10;
        int end = content.indexOf("\"", start);
        return content.substring(start, end);
    }

    /**
     * AES 解密 payload
     */
    private String decryptPayload(String encryptedPayload) {
        try {
            byte[] keyBytes = AES_KEY.getBytes(StandardCharsets.UTF_8);
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] key = md.digest(keyBytes);

            SecretKeySpec secretKey = new SecretKeySpec(key, "AES");
            Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey);

            byte[] decrypted = cipher.doFinal(Base64.decode(encryptedPayload, Base64.DEFAULT));
            String json = new String(decrypted, StandardCharsets.UTF_8);

            // 解析 JSON，获取当前 App 的 URL
            JSONObject configs = new JSONObject(json);
            return configs.optString(appUuid, null);

        } catch (Exception e) {
            Log.e(TAG, "解密失败", e);
            return null;
        }
    }

    /**
     * 从 FlashPack 官方 API 获取配置（兜底）
     */
    private String fetchConfigFromFallback() {
        try {
            String url = FALLBACK_API + "/" + appUuid;
            Log.d(TAG, "请求兜底 API: " + url);

            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);

            if (conn.getResponseCode() != 200) {
                return null;
            }

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            reader.close();

            JSONObject response = new JSONObject(sb.toString());
            return response.optString("url", null);

        } catch (Exception e) {
            Log.e(TAG, "兜底 API 请求失败", e);
            return null;
        }
    }

    /**
     * 启动 WebView Activity
     */
    private void launchWebView(String url) {
        Log.d(TAG, "跳转到 WebView: " + url);
        Intent intent = new Intent(this, WebViewActivity.class);
        intent.putExtra("url", url);
        startActivity(intent);
        finish();
    }

    /**
     * 更新状态文本
     */
    private void updateStatus(String status, int progress) {
        statusText.setText(status);
        percentText.setText(progress + "%");
    }

    /**
     * 动画更新进度条
     */
    private void animateProgress(int from, int to, int duration, String status) {
        ObjectAnimator animator = ObjectAnimator.ofInt(progressBar, "progress", from, to);
        animator.setDuration(duration);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        animator.start();

        statusText.setText(status);
        percentText.setText(to + "%");
    }

    /**
     * 显示错误
     */
    private void showError(String message) {
        statusText.setText(message);
        statusText.setTextColor(getResources().getColor(android.R.color.holo_red_light));

        // 3秒后重试
        new Handler().postDelayed(this::startLoading, 3000);
    }

    /**
     * 字节数组转十六进制字符串
     */
    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02X", b));
        }
        return sb.toString();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}

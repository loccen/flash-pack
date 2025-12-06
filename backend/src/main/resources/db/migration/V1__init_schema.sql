-- ============================================
-- FlashPack 初始数据库结构 V1
-- ============================================

-- 1. 用户表
CREATE TABLE IF NOT EXISTS sys_user (
    user_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '用户ID',
    username VARCHAR(64) NOT NULL UNIQUE COMMENT '用户名',
    password VARCHAR(255) NOT NULL COMMENT '密码(BCrypt加密)',
    email VARCHAR(128) COMMENT '邮箱',
    phone VARCHAR(20) COMMENT '手机号',
    balance DECIMAL(12, 2) DEFAULT 0.00 COMMENT '账户余额',
    api_token VARCHAR(64) UNIQUE COMMENT 'API访问令牌',
    status TINYINT DEFAULT 1 COMMENT '状态: 0-禁用, 1-正常',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_username (username),
    INDEX idx_api_token (api_token)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. 配置分片表
CREATE TABLE IF NOT EXISTS app_config_shard (
    shard_id BIGINT PRIMARY KEY AUTO_INCREMENT,
    npm_package_name VARCHAR(128) NOT NULL UNIQUE,
    app_count INT DEFAULT 0,
    max_app_count INT DEFAULT 500,
    last_publish_at DATETIME,
    publish_version VARCHAR(20) DEFAULT '1.0.0',
    status VARCHAR(20) DEFAULT 'ACTIVE',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_npm_package (npm_package_name),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. 应用信息表
CREATE TABLE IF NOT EXISTS app_info (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    uuid VARCHAR(36) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    name VARCHAR(128) NOT NULL,
    icon_url VARCHAR(512),
    splash_url VARCHAR(512),
    package_name VARCHAR(128) NOT NULL,
    current_target_url VARCHAR(1024) NOT NULL,
    ios_jump_domain VARCHAR(256),
    shard_id BIGINT,
    apk_download_url VARCHAR(512),
    ios_config_url VARCHAR(512),
    status VARCHAR(20) DEFAULT 'PENDING',
    build_count INT DEFAULT 0,
    last_build_at DATETIME,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_uuid (uuid),
    INDEX idx_package_name (package_name),
    INDEX idx_status (status),
    INDEX idx_shard_id (shard_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. 应用证书表
CREATE TABLE IF NOT EXISTS app_keystore (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    app_id BIGINT NOT NULL UNIQUE,
    oss_path VARCHAR(512) NOT NULL,
    store_password VARCHAR(512) NOT NULL,
    key_password VARCHAR(512) NOT NULL,
    key_alias VARCHAR(128) NOT NULL,
    signature_hash VARCHAR(128),
    valid_until DATETIME NOT NULL,
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_app_id (app_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. 构建任务表
CREATE TABLE IF NOT EXISTS build_task (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    app_id BIGINT NOT NULL,
    task_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) DEFAULT 'PENDING',
    progress INT DEFAULT 0,
    log_content TEXT,
    error_message TEXT,
    output_path VARCHAR(512),
    started_at DATETIME,
    finished_at DATETIME,
    heartbeat_at DATETIME COMMENT '心跳时间',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_app_id (app_id),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. 操作日志表
CREATE TABLE IF NOT EXISTS operation_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT,
    app_id BIGINT,
    operation VARCHAR(64) NOT NULL,
    description VARCHAR(512),
    ip_address VARCHAR(45),
    user_agent VARCHAR(512),
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_app_id (app_id),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 初始数据
INSERT IGNORE INTO sys_user (username, password, email, balance, status) VALUES
('admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTOVMQq', 'admin@flashpack.com', 10000.00, 1);

INSERT IGNORE INTO app_config_shard (npm_package_name, app_count, status) VALUES
('@flashpack/shard-001', 0, 'ACTIVE');

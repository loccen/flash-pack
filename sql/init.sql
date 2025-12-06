-- ============================================
-- FlashPack 数据库初始化脚本
-- ============================================

-- 创建数据库
CREATE DATABASE IF NOT EXISTS flashpack 
    DEFAULT CHARACTER SET utf8mb4 
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE flashpack;

-- ============================================
-- 1. 用户表 sys_user
-- ============================================
CREATE TABLE IF NOT EXISTS sys_user (
    user_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '用户ID',
    username VARCHAR(64) NOT NULL UNIQUE COMMENT '用户名',
    password VARCHAR(255) NOT NULL COMMENT '密码(BCrypt加密)',
    email VARCHAR(128) COMMENT '邮箱',
    phone VARCHAR(20) COMMENT '手机号',
    balance DECIMAL(12, 2) DEFAULT 0.00 COMMENT '账户余额/点数',
    api_token VARCHAR(64) UNIQUE COMMENT 'API访问令牌',
    status TINYINT DEFAULT 1 COMMENT '状态: 0-禁用, 1-正常',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_username (username),
    INDEX idx_api_token (api_token)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统用户表';

-- ============================================
-- 2. 应用信息表 app_info
-- ============================================
CREATE TABLE IF NOT EXISTS app_info (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '自增主键',
    uuid VARCHAR(36) NOT NULL UNIQUE COMMENT '应用唯一标识符(UUID)',
    user_id BIGINT NOT NULL COMMENT '归属用户ID',
    name VARCHAR(128) NOT NULL COMMENT '应用名称',
    icon_url VARCHAR(512) COMMENT '应用图标URL',
    splash_url VARCHAR(512) COMMENT '启动图URL',
    package_name VARCHAR(128) NOT NULL COMMENT 'Android包名',
    current_target_url VARCHAR(1024) NOT NULL COMMENT '当前生效的H5目标地址',
    ios_jump_domain VARCHAR(256) COMMENT 'iOS跳板自定义CNAME域名',
    shard_id BIGINT COMMENT '所属配置分片ID',
    apk_download_url VARCHAR(512) COMMENT 'APK下载地址',
    ios_config_url VARCHAR(512) COMMENT 'iOS描述文件下载地址',
    status VARCHAR(20) DEFAULT 'PENDING' COMMENT '状态: PENDING-待构建, BUILDING-构建中, ACTIVE-正常, BANNED-封禁',
    build_count INT DEFAULT 0 COMMENT '构建次数',
    last_build_at DATETIME COMMENT '最后构建时间',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_user_id (user_id),
    INDEX idx_uuid (uuid),
    INDEX idx_package_name (package_name),
    INDEX idx_status (status),
    INDEX idx_shard_id (shard_id),
    CONSTRAINT fk_app_user FOREIGN KEY (user_id) REFERENCES sys_user(user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='应用信息表';

-- ============================================
-- 3. 应用证书表 app_keystore (持久化签名的关键)
-- ============================================
CREATE TABLE IF NOT EXISTS app_keystore (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '自增主键',
    app_id BIGINT NOT NULL UNIQUE COMMENT '关联应用ID',
    oss_path VARCHAR(512) NOT NULL COMMENT 'JKS证书在OSS上的存储路径',
    store_password VARCHAR(512) NOT NULL COMMENT '证书库密码(AES加密)',
    key_password VARCHAR(512) NOT NULL COMMENT '密钥密码(AES加密)',
    key_alias VARCHAR(128) NOT NULL COMMENT '密钥别名(AES加密)',
    signature_hash VARCHAR(128) COMMENT '证书签名SHA256哈希',
    valid_until DATETIME NOT NULL COMMENT '有效期截止时间',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_app_id (app_id),
    CONSTRAINT fk_keystore_app FOREIGN KEY (app_id) REFERENCES app_info(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='应用证书存储表';

-- ============================================
-- 4. 配置分片表 app_config_shard
-- ============================================
CREATE TABLE IF NOT EXISTS app_config_shard (
    shard_id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '分片ID',
    npm_package_name VARCHAR(128) NOT NULL UNIQUE COMMENT 'NPM包名(如@flashpack/shard-001)',
    app_count INT DEFAULT 0 COMMENT '当前包内App计数',
    max_app_count INT DEFAULT 500 COMMENT '每个分片最大App数量',
    last_publish_at DATETIME COMMENT '最后发布时间',
    publish_version VARCHAR(20) DEFAULT '1.0.0' COMMENT '当前发布版本号',
    status VARCHAR(20) DEFAULT 'ACTIVE' COMMENT '状态: ACTIVE-正常, FULL-已满, DISABLED-禁用',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_npm_package (npm_package_name),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='配置分片表';

-- ============================================
-- 5. 构建任务表 build_task
-- ============================================
CREATE TABLE IF NOT EXISTS build_task (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '任务ID',
    app_id BIGINT NOT NULL COMMENT '关联应用ID',
    task_type VARCHAR(20) NOT NULL COMMENT '任务类型: ANDROID-Android构建, IOS-iOS描述文件',
    status VARCHAR(20) DEFAULT 'PENDING' COMMENT '状态: PENDING-等待中, RUNNING-执行中, SUCCESS-成功, FAILED-失败',
    progress INT DEFAULT 0 COMMENT '进度百分比(0-100)',
    log_content TEXT COMMENT '构建日志',
    error_message TEXT COMMENT '错误信息',
    output_path VARCHAR(512) COMMENT '输出文件路径',
    started_at DATETIME COMMENT '开始时间',
    finished_at DATETIME COMMENT '完成时间',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_app_id (app_id),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at),
    CONSTRAINT fk_task_app FOREIGN KEY (app_id) REFERENCES app_info(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='构建任务表';

-- ============================================
-- 6. 操作日志表 operation_log
-- ============================================
CREATE TABLE IF NOT EXISTS operation_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '日志ID',
    user_id BIGINT COMMENT '操作用户ID',
    app_id BIGINT COMMENT '关联应用ID',
    operation VARCHAR(64) NOT NULL COMMENT '操作类型',
    description VARCHAR(512) COMMENT '操作描述',
    ip_address VARCHAR(45) COMMENT 'IP地址',
    user_agent VARCHAR(512) COMMENT '用户代理',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_user_id (user_id),
    INDEX idx_app_id (app_id),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='操作日志表';

-- ============================================
-- 初始数据
-- ============================================

-- 插入默认管理员用户 (密码: admin123)
INSERT INTO sys_user (username, password, email, balance, status) VALUES
('admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTOVMQq', 'admin@flashpack.com', 10000.00, 1);

-- 插入第一个配置分片
INSERT INTO app_config_shard (npm_package_name, app_count, status) VALUES
('@flashpack/shard-001', 0, 'ACTIVE');

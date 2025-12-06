-- 初始数据

-- 插入默认管理员用户 (密码: admin123)
INSERT IGNORE INTO sys_user (username, password, email, balance, status) VALUES
('admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTOVMQq', 'admin@flashpack.com', 10000.00, 1);

-- 插入第一个配置分片
INSERT IGNORE INTO app_config_shard (npm_package_name, app_count, status) VALUES
('@flashpack/shard-001', 0, 'ACTIVE');

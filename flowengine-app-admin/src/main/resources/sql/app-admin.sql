-- FlowEngine App Admin 模块数据库脚本
-- 创建时间: 2026-04-05
-- 描述: 应用管理模块数据表

-- ----------------------------
-- 1. 应用信息表 app_info
-- ----------------------------
DROP TABLE IF EXISTS `app_info`;
CREATE TABLE `app_info` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '应用ID',
  `name` varchar(100) NOT NULL COMMENT '应用名称',
  `app_key` varchar(64) NOT NULL COMMENT '应用Key(用于API认证)',
  `app_secret` varchar(128) DEFAULT NULL COMMENT '应用密钥',
  `description` varchar(500) DEFAULT NULL COMMENT '应用描述',
  `icon` varchar(500) DEFAULT NULL COMMENT '应用图标URL',
  `cover_image` varchar(500) DEFAULT NULL COMMENT '封面图片URL',
  `screenshot_urls` text COMMENT '截图URL(JSON数组)',
  `app_type` tinyint DEFAULT NULL COMMENT '应用类型(1-企业内部 2-移动端H5 3-小程序)',
  `package_name` varchar(255) DEFAULT NULL COMMENT 'Android包名',
  `bundle_id` varchar(255) DEFAULT NULL COMMENT 'iOS BundleID',
  `version` varchar(50) DEFAULT NULL COMMENT '当前版本号',
  `min_version` varchar(50) DEFAULT NULL COMMENT '最低版本号',
  `update_content` varchar(1000) DEFAULT NULL COMMENT '版本更新内容',
  `status` tinyint DEFAULT '1' COMMENT '状态(1-开发中 2-测试中 3-已上线 4-已下架)',
  `category_id` bigint DEFAULT NULL COMMENT '分类ID',
  `tags` varchar(500) DEFAULT NULL COMMENT '标签(JSON数组)',
  `sort` int DEFAULT '0' COMMENT '排序',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志(0-存在 1-删除)',
  `tenant_id` varchar(12) DEFAULT '000000' COMMENT '租户编号',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_app_key` (`app_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用信息表';

-- ----------------------------
-- 2. Logo配置表 app_logo
-- ----------------------------
DROP TABLE IF EXISTS `app_logo`;
CREATE TABLE `app_logo` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT 'Logo配置ID',
  `app_id` bigint NOT NULL COMMENT '应用ID',
  `logo_name` varchar(100) DEFAULT NULL COMMENT 'Logo名称',
  `logo_path` varchar(500) DEFAULT NULL COMMENT 'Logo图片路径(PC)',
  `logo_size` varchar(50) DEFAULT NULL COMMENT 'Logo尺寸',
  `mobile_logo_name` varchar(100) DEFAULT NULL COMMENT '移动端Logo名称',
  `mobile_logo_path` varchar(500) DEFAULT NULL COMMENT '移动端Logo图片路径',
  `mobile_logo_size` varchar(50) DEFAULT NULL COMMENT '移动端Logo尺寸',
  `favicon_path` varchar(500) DEFAULT NULL COMMENT 'Favicon路径',
  `is_default` tinyint DEFAULT '0' COMMENT '是否默认Logo(0-否 1-是)',
  `user_list` varchar(500) DEFAULT NULL COMMENT '用户权限列表(JSON数组)',
  `dept_list` varchar(500) DEFAULT NULL COMMENT '部门权限列表(JSON数组)',
  `role_list` varchar(500) DEFAULT NULL COMMENT '角色权限列表(JSON数组)',
  `sort` int DEFAULT '0' COMMENT '排序',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志(0-存在 1-删除)',
  `tenant_id` varchar(12) DEFAULT '000000' COMMENT '租户编号',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='Logo配置表';

-- ----------------------------
-- 3. 登录页配置表 app_login_page_config
-- ----------------------------
DROP TABLE IF EXISTS `app_login_page_config`;
CREATE TABLE `app_login_page_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '配置ID',
  `app_id` bigint NOT NULL COMMENT '应用ID',
  `config_name` varchar(100) NOT NULL COMMENT '配置名称',
  `config_type` tinyint DEFAULT '1' COMMENT '配置类型(1-通用 2-企业定制)',
  `enable_register` tinyint DEFAULT '1' COMMENT '是否允许注册(0-否 1-是)',
  `enable_forgot_password` tinyint DEFAULT '1' COMMENT '是否允许忘记密码(0-否 1-是)',
  `enable_remember_me` tinyint DEFAULT '1' COMMENT '是否显示记住我(0-否 1-是)',
  `enable_social_login` varchar(255) DEFAULT NULL COMMENT '是否启用社交登录(JSON数组:wechat/qq/weibo)',
  `enable_qr_code` tinyint DEFAULT '0' COMMENT '是否启用二维码登录(0-否 1-是)',
  `enable_face_login` tinyint DEFAULT '0' COMMENT '是否启用人脸登录(0-否 1-是)',
  `default_role_id` bigint DEFAULT NULL COMMENT '注册默认角色ID',
  `agreement_url` varchar(255) DEFAULT NULL COMMENT '用户协议URL',
  `privacy_url` varchar(255) DEFAULT NULL COMMENT '隐私政策URL',
  `status` tinyint DEFAULT '1' COMMENT '状态(0-禁用 1-启用)',
  `sort` int DEFAULT '0' COMMENT '排序',
  `is_active` tinyint DEFAULT '0' COMMENT '是否激活(同一时间只能有一个激活配置)',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志(0-存在 1-删除)',
  `tenant_id` varchar(12) DEFAULT '000000' COMMENT '租户编号',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='登录页配置表';

-- ----------------------------
-- 4. 登录页样式表 app_login_page_style
-- ----------------------------
DROP TABLE IF EXISTS `app_login_page_style`;
CREATE TABLE `app_login_page_style` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '样式ID',
  `config_id` bigint NOT NULL COMMENT '所属配置ID',
  `style_name` varchar(100) NOT NULL COMMENT '样式名称',
  `layout_type` tinyint DEFAULT '1' COMMENT '布局类型(1-左右分栏 2-居中卡片 3-全屏背景)',
  `background_type` tinyint DEFAULT '1' COMMENT '背景类型(1-纯色 2-渐变 3-图片 4-视频)',
  `background_color` varchar(50) DEFAULT NULL COMMENT '背景颜色(纯色)',
  `gradient_from` varchar(50) DEFAULT NULL COMMENT '渐变起始颜色',
  `gradient_to` varchar(50) DEFAULT NULL COMMENT '渐变结束颜色',
  `background_image` varchar(500) DEFAULT NULL COMMENT '背景图片URL',
  `background_video` varchar(500) DEFAULT NULL COMMENT '背景视频URL',
  `logo_position` varchar(20) DEFAULT 'center' COMMENT 'Logo位置(left/center/right)',
  `show_remember_me` tinyint DEFAULT '1' COMMENT '是否显示记住我(0-否 1-是)',
  `show_forgot_password` tinyint DEFAULT '1' COMMENT '是否显示忘记密码(0-否 1-是)',
  `show_register` tinyint DEFAULT '1' COMMENT '是否显示注册(0-否 1-是)',
  `show_agreement` tinyint DEFAULT '1' COMMENT '是否显示用户协议(0-否 1-是)',
  `custom_css` text COMMENT '自定义CSS',
  `is_active` tinyint DEFAULT '0' COMMENT '是否启用(0-否 1-是)',
  `sort` int DEFAULT '0' COMMENT '排序',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志(0-存在 1-删除)',
  `tenant_id` varchar(12) DEFAULT '000000' COMMENT '租户编号',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门',
  `create_by` bigint DEFAULT NULL COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` bigint DEFAULT NULL COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='登录页样式表';

-- ----------------------------
-- 5. 初始化数据
-- ----------------------------
-- 插入示例应用
INSERT INTO `app_info` (`id`, `name`, `app_key`, `app_secret`, `description`, `app_type`, `status`, `sort`, `tenant_id`, `create_by`, `create_time`) VALUES
(1, 'FlowEngine工作流', 'APP12345678', 'SECRET1234567890123456', '企业级工作流引擎平台', 1, 3, 1, '000000', 1, NOW());

-- 插入示例Logo配置
INSERT INTO `app_logo` (`id`, `app_id`, `logo_name`, `logo_path`, `is_default`, `sort`, `tenant_id`, `create_by`, `create_time`) VALUES
(1, 1, '默认Logo', NULL, 1, 1, '000000', 1, NOW());

-- 插入示例登录页配置
INSERT INTO `app_login_page_config` (`id`, `app_id`, `config_name`, `config_type`, `enable_register`, `enable_forgot_password`, `enable_remember_me`, `enable_qr_code`, `is_active`, `status`, `sort`, `tenant_id`, `create_by`, `create_time`) VALUES
(1, 1, '默认登录配置', 1, 1, 1, 1, 0, 1, 1, 1, '000000', 1, NOW());

-- 插入示例登录页样式
INSERT INTO `app_login_page_style` (`id`, `config_id`, `style_name`, `layout_type`, `background_type`, `background_color`, `gradient_from`, `gradient_to`, `logo_position`, `show_remember_me`, `show_forgot_password`, `show_register`, `show_agreement`, `is_active`, `sort`, `tenant_id`, `create_by`, `create_time`) VALUES
(1, 1, '默认样式', 1, 2, NULL, '#667eea', '#764ba2', 'center', 1, 1, 1, 1, 1, 1, '000000', 1, NOW());

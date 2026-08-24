-- =============================================
-- 问卷调查模块 SQL
-- @author chenweihua
-- =============================================

-- ----------------------------
-- 1. 问卷调查表
-- ----------------------------
DROP TABLE IF EXISTS `community_questionnaire`;
CREATE TABLE `community_questionnaire` (
  `id` bigint NOT NULL COMMENT '问卷ID',
  `title` varchar(200) NOT NULL COMMENT '问卷标题',
  `description` varchar(2000) DEFAULT NULL COMMENT '问卷描述',
  `cover_image` varchar(500) DEFAULT NULL COMMENT '封面图片',
  `user_id` bigint DEFAULT NULL COMMENT '用户ID',
  `user_name` varchar(100) DEFAULT NULL COMMENT '用户名称',
  `user_avatar` varchar(500) DEFAULT NULL COMMENT '用户头像',
  `status` varchar(20) NOT NULL DEFAULT 'draft' COMMENT '问卷状态：draft-草稿 published-已发布 closed-已关闭',
  `start_time` datetime DEFAULT NULL COMMENT '开始时间',
  `end_time` datetime DEFAULT NULL COMMENT '结束时间',
  `is_anonymous` varchar(1) NOT NULL DEFAULT '0' COMMENT '是否匿名：0-否 1-是',
  `allow_multiple` varchar(1) NOT NULL DEFAULT '0' COMMENT '允许重复回答：0-否 1-是',
  `view_count` int NOT NULL DEFAULT '0' COMMENT '浏览数量',
  `answer_count` int NOT NULL DEFAULT '0' COMMENT '回答数量',
  `publish_time` datetime DEFAULT NULL COMMENT '发布时间',
  `close_time` datetime DEFAULT NULL COMMENT '关闭时间',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0代表存在 2代表删除）',
  `tenant_code` varchar(12) DEFAULT 'default' COMMENT '租户编码',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_status` (`status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='问卷调查表';

-- ----------------------------
-- 2. 问卷题目表
-- ----------------------------
DROP TABLE IF EXISTS `community_questionnaire_question`;
CREATE TABLE `community_questionnaire_question` (
  `id` bigint NOT NULL COMMENT '题目ID',
  `questionnaire_id` bigint NOT NULL COMMENT '问卷ID',
  `question_no` int NOT NULL COMMENT '题目编号',
  `question_type` varchar(20) NOT NULL COMMENT '题目类型：single-单选 multiple-多选 input-输入',
  `question_title` varchar(500) NOT NULL COMMENT '题目标题',
  `options` text COMMENT '选项（用|||分隔）',
  `is_required` varchar(1) NOT NULL DEFAULT '1' COMMENT '是否必填：0-否 1-是',
  `sort` int NOT NULL DEFAULT '0' COMMENT '排序',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0代表存在 2代表删除）',
  `tenant_code` varchar(12) DEFAULT 'default' COMMENT '租户编码',
  PRIMARY KEY (`id`),
  KEY `idx_questionnaire_id` (`questionnaire_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='问卷题目表';

-- ----------------------------
-- 3. 问卷回答表
-- ----------------------------
DROP TABLE IF EXISTS `community_questionnaire_answer`;
CREATE TABLE `community_questionnaire_answer` (
  `id` bigint NOT NULL COMMENT '回答ID',
  `questionnaire_id` bigint NOT NULL COMMENT '问卷ID',
  `user_id` bigint DEFAULT NULL COMMENT '用户ID',
  `user_name` varchar(100) DEFAULT NULL COMMENT '用户名称',
  `user_avatar` varchar(500) DEFAULT NULL COMMENT '用户头像',
  `ip_address` varchar(128) DEFAULT NULL COMMENT 'IP地址',
  `submit_time` datetime DEFAULT NULL COMMENT '提交时间',
  `answers` text COMMENT '回答内容（JSON格式）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0代表存在 2代表删除）',
  `tenant_code` varchar(12) DEFAULT 'default' COMMENT '租户编码',
  PRIMARY KEY (`id`),
  KEY `idx_questionnaire_id` (`questionnaire_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_submit_time` (`submit_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='问卷回答表';

-- ----------------------------
-- 4. 测试数据
-- ----------------------------

-- 插入问卷数据
INSERT INTO `community_questionnaire` (`id`, `title`, `description`, `user_id`, `user_name`, `status`, `start_time`, `end_time`, `is_anonymous`, `allow_multiple`, `view_count`, `answer_count`, `create_time`, `del_flag`, `tenant_code`) VALUES
(1, '员工满意度调查问卷', '感谢您参与本次员工满意度调查，您的意见对我们非常重要。', 1, '管理员', 'published', '2026-01-01 00:00:00', '2026-12-31 23:59:59', '0', '0', 156, 45, '2026-01-01 10:00:00', '0', 'default'),
(2, '产品使用反馈调查', '了解用户对我们产品的使用体验和意见建议', 1, '管理员', 'draft', '2026-04-01 00:00:00', '2026-06-30 23:59:59', '0', '0', 23, 0, '2026-03-15 14:30:00', '0', 'default'),
(3, '年会活动意见征集', '请告诉我们您对今年年会的期待和建议', 1, '管理员', 'published', '2026-02-01 00:00:00', '2026-03-15 23:59:59', '1', '0', 89, 67, '2026-02-01 09:00:00', '0', 'default');

-- 插入题目数据
INSERT INTO `community_questionnaire_question` (`id`, `questionnaire_id`, `question_no`, `question_type`, `question_title`, `options`, `is_required`, `sort`, `create_time`, `del_flag`, `tenant_code`) VALUES
(1, 1, 1, 'single', '您对目前的工作环境满意吗？', '非常满意|||满意|||一般|||不满意|||非常不满意', '1', 1, '2026-01-01 10:05:00', '0', 'default'),
(2, 1, 2, 'single', '您对公司的培训机会满意吗？', '非常满意|||满意|||一般|||不满意|||非常不满意', '1', 2, '2026-01-01 10:06:00', '0', 'default'),
(3, 1, 3, 'multiple', '您希望公司提供哪些方面的培训？', '技术技能|||管理能力|||沟通技巧|||职业规划|||其他', '1', 3, '2026-01-01 10:07:00', '0', 'default'),
(4, 1, 4, 'input', '您对公司的其他建议或意见', NULL, '0', 4, '2026-01-01 10:08:00', '0', 'default'),
(5, 2, 1, 'single', '您是通过什么渠道了解到我们产品的？', '搜索引擎|||朋友推荐|||社交媒体|||广告|||其他', '1', 1, '2026-03-15 14:35:00', '0', 'default'),
(6, 2, 2, 'single', '您对我们产品的整体评价是？', '非常好|||好|||一般|||差|||非常差', '1', 2, '2026-03-15 14:36:00', '0', 'default'),
(7, 3, 1, 'single', '您希望年会以什么形式举办？', '晚宴|||晚会|||团建活动|||户外拓展', '1', 1, '2026-02-01 09:05:00', '0', 'default'),
(8, 3, 2, 'multiple', '您希望在年会中参与哪些环节？', '节目表演|||抽奖环节|||互动游戏|||颁奖典礼|||合影留念', '0', 2, '2026-02-01 09:06:00', '0', 'default');

-- 插入回答数据
INSERT INTO `community_questionnaire_answer` (`id`, `questionnaire_id`, `user_id`, `user_name`, `ip_address`, `submit_time`, `answers`, `create_time`, `del_flag`, `tenant_code`) VALUES
(1, 1, 2, '张三', '192.168.1.100', '2026-01-15 10:30:00', '{"1": "满意", "2": "一般", "3": ["技术技能", "管理能力"], "4": "希望增加更多的培训机会"}', '2026-01-15 10:30:00', '0', 'default'),
(2, 1, 3, '李四', '192.168.1.101', '2026-01-16 14:20:00', '{"1": "非常满意", "2": "满意", "3": ["技术技能", "沟通技巧"], "4": ""}', '2026-01-16 14:20:00', '0', 'default'),
(3, 1, 4, '王五', '192.168.1.102', '2026-01-17 09:15:00', '{"1": "一般", "2": "不满意", "3": ["职业规划"], "4": "希望公司能提供更多的发展机会"}', '2026-01-17 09:15:00', '0', 'default'),
(4, 3, NULL, '匿名用户', '192.168.1.103', '2026-02-10 16:45:00', '{"7": "晚会", "8": ["节目表演", "抽奖环节"]}', '2026-02-10 16:45:00', '0', 'default'),
(5, 3, NULL, '匿名用户', '192.168.1.104', '2026-02-11 11:20:00', '{"7": "团建活动", "8": ["互动游戏", "颁奖典礼"]}', '2026-02-11 11:20:00', '0', 'default');

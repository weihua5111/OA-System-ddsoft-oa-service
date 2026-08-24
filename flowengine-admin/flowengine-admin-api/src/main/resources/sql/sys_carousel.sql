-- ===============================================================
-- 轮播图表 sys_carousel 建表脚本
-- 适用于 PostgreSQL 数据库
-- ===============================================================

-- 创建表
CREATE TABLE IF NOT EXISTS "sys_carousel" (
    "id"              BIGINT PRIMARY KEY,
    "name"            VARCHAR(100) COMMENT '轮播图名称',
    "title"           VARCHAR(200) COMMENT '轮播图标题',
    "image"           VARCHAR(500) COMMENT '轮播图片URL',
    "url"             VARCHAR(500) COMMENT '跳转链接',
    "link"            VARCHAR(500) COMMENT '跳转链接(别名)',
    "type"            VARCHAR(50)  COMMENT '轮播图类型/位置标识',
    "status"          SMALLINT    DEFAULT 0 COMMENT '状态：0-禁用，1-启用',
    "sort"            INT         DEFAULT 0 COMMENT '排序值',
    "extend1"         VARCHAR(200) COMMENT '扩展字段1',
    "extend2"         VARCHAR(200) COMMENT '扩展字段2',
    "extend3"         VARCHAR(200) COMMENT '扩展字段3',
    "remark"         VARCHAR(500) COMMENT '备注',
    "tenant_id"       BIGINT      DEFAULT 1 COMMENT '租户ID',
    "create_by"       VARCHAR(64)  COMMENT '创建者',
    "create_time"     TIMESTAMP    COMMENT '创建时间',
    "update_by"       VARCHAR(64)  COMMENT '更新者',
    "update_time"     TIMESTAMP    COMMENT '更新时间',
    "del_flag"        SMALLINT    DEFAULT 0 COMMENT '删除标志：0-未删除，1-已删除'
);

-- 添加表注释
COMMENT ON TABLE "sys_carousel" IS '轮播图表';
COMMENT ON COLUMN "sys_carousel"."id" IS '主键ID';
COMMENT ON COLUMN "sys_carousel"."name" IS '轮播图名称';
COMMENT ON COLUMN "sys_carousel"."title" IS '轮播图标题';
COMMENT ON COLUMN "sys_carousel"."image" IS '轮播图片URL';
COMMENT ON COLUMN "sys_carousel"."url" IS '跳转链接';
COMMENT ON COLUMN "sys_carousel"."link" IS '跳转链接(别名)';
COMMENT ON COLUMN "sys_carousel"."type" IS '轮播图类型/位置标识';
COMMENT ON COLUMN "sys_carousel"."status" IS '状态：0-禁用，1-启用';
COMMENT ON COLUMN "sys_carousel"."sort" IS '排序值';
COMMENT ON COLUMN "sys_carousel"."extend1" IS '扩展字段1';
COMMENT ON COLUMN "sys_carousel"."extend2" IS '扩展字段2';
COMMENT ON COLUMN "sys_carousel"."extend3" IS '扩展字段3';
COMMENT ON COLUMN "sys_carousel"."remark" IS '备注';
COMMENT ON COLUMN "sys_carousel"."tenant_id" IS '租户ID';
COMMENT ON COLUMN "sys_carousel"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_carousel"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_carousel"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_carousel"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_carousel"."del_flag" IS '删除标志';

-- 创建索引
CREATE INDEX "idx_sys_carousel_type" ON "sys_carousel" ("type");
CREATE INDEX "idx_sys_carousel_status" ON "sys_carousel" ("status");
CREATE INDEX "idx_sys_carousel_sort" ON "sys_carousel" ("sort");
CREATE INDEX "idx_sys_carousel_del_flag" ON "sys_carousel" ("del_flag");

-- ===============================================================
-- MySQL 版本（如果需要）
-- ===============================================================
-- CREATE TABLE IF NOT EXISTS `sys_carousel` (
--     `id`            BIGINT NOT NULL COMMENT '主键ID',
--     `name`          VARCHAR(100) DEFAULT NULL COMMENT '轮播图名称',
--     `title`         VARCHAR(200) DEFAULT NULL COMMENT '轮播图标题',
--     `image`         VARCHAR(500) DEFAULT NULL COMMENT '轮播图片URL',
--     `url`           VARCHAR(500) DEFAULT NULL COMMENT '跳转链接',
--     `link`          VARCHAR(500) DEFAULT NULL COMMENT '跳转链接(别名)',
--     `type`          VARCHAR(50) DEFAULT NULL COMMENT '轮播图类型/位置标识',
--     `status`        TINYINT(1) DEFAULT 0 COMMENT '状态：0-禁用，1-启用',
--     `sort`          INT DEFAULT 0 COMMENT '排序值',
--     `extend1`       VARCHAR(200) DEFAULT NULL COMMENT '扩展字段1',
--     `extend2`       VARCHAR(200) DEFAULT NULL COMMENT '扩展字段2',
--     `extend3`       VARCHAR(200) DEFAULT NULL COMMENT '扩展字段3',
--     `remark`        VARCHAR(500) DEFAULT NULL COMMENT '备注',
--     `tenant_id`     BIGINT DEFAULT 1 COMMENT '租户ID',
--     `create_by`     VARCHAR(64) DEFAULT NULL COMMENT '创建者',
--     `create_time`   DATETIME DEFAULT NULL COMMENT '创建时间',
--     `update_by`     VARCHAR(64) DEFAULT NULL COMMENT '更新者',
--     `update_time`   DATETIME DEFAULT NULL COMMENT '更新时间',
--     `del_flag`      TINYINT(1) DEFAULT 0 COMMENT '删除标志',
--     PRIMARY KEY (`id`),
--     KEY `idx_carousel_type` (`type`),
--     KEY `idx_carousel_status` (`status`),
--     KEY `idx_carousel_sort` (`sort`),
--     KEY `idx_carousel_del_flag` (`del_flag`)
-- ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='轮播图表';

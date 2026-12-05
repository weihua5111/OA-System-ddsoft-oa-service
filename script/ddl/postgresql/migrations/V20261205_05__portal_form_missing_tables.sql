-- ================================================================
-- 门户图集与表单预警缺失表补齐
-- 生成日期: 2026-12-05
-- 来源：PO（含继承链）+ Mapper 注解 SQL + 现有库同名列类型惯例
-- 范围：前端 oa-web 实际在调的功能所依赖、但库中不存在的表
-- ================================================================

-- sys_portal_atlas（PO: flowengine-portal-domain\src\main\java\org\flowengine\portal\domain\model\entity\PortalAtlas.java）
CREATE TABLE IF NOT EXISTS sys_portal_atlas (
    id BIGINT PRIMARY KEY,
    atlas_name VARCHAR(255),
    atlas_desc VARCHAR(255),
    picture_url VARCHAR(255),
    status VARCHAR(16),
    sort_no INTEGER,
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1),
    tenant_code VARCHAR(12)
);

-- form_warning（PO: flowengine-form-api\src\main\java\org\flowengine\infrastructure\form\persistence\FormWarningPO.java）
CREATE TABLE IF NOT EXISTS form_warning (
    id BIGINT PRIMARY KEY,
    form_design_id INTEGER,
    name VARCHAR(100),
    min_num VARCHAR(255),
    max_num VARCHAR(255),
    user_name VARCHAR(100),
    user_list TEXT,
    color VARCHAR(20),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN form_warning.id IS '主键ID';
COMMENT ON COLUMN form_warning.form_design_id IS '表单设计ID';
COMMENT ON COLUMN form_warning.name IS '名称';
COMMENT ON COLUMN form_warning.min_num IS '最小值';
COMMENT ON COLUMN form_warning.max_num IS '最大值';
COMMENT ON COLUMN form_warning.user_name IS '人员名称';
COMMENT ON COLUMN form_warning.user_list IS '人员列表';
COMMENT ON COLUMN form_warning.color IS '颜色';
COMMENT ON COLUMN form_warning.create_by IS '创建者';
COMMENT ON COLUMN form_warning.create_time IS '创建时间';
COMMENT ON COLUMN form_warning.update_by IS '更新者';
COMMENT ON COLUMN form_warning.update_time IS '更新时间';
COMMENT ON COLUMN form_warning.del_flag IS '删除标志';

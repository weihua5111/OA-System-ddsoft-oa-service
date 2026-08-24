-- ===============================================================
-- FlowEngine 应用管理 fe_app / fe_app_classify 表结构补齐脚本
-- 适用场景：历史库已创建旧版 fe_app、fe_app_classify，但当前后端实体
--          AppEntity / AppClassifyEntity 使用 app_code、classify_name 等新字段。
-- 执行后可修复访问 /app-admin 时 PostgreSQL 报 column does not exist 的问题。
-- ===============================================================

-- ---------- 应用分类表字段补齐 ----------
ALTER TABLE fe_app_classify ADD COLUMN IF NOT EXISTS classify_name VARCHAR(100);
ALTER TABLE fe_app_classify ADD COLUMN IF NOT EXISTS classify_code VARCHAR(50);
ALTER TABLE fe_app_classify ADD COLUMN IF NOT EXISTS type VARCHAR(50);
ALTER TABLE fe_app_classify ADD COLUMN IF NOT EXISTS path VARCHAR(500);
ALTER TABLE fe_app_classify ADD COLUMN IF NOT EXISTS background_color VARCHAR(20);
ALTER TABLE fe_app_classify ADD COLUMN IF NOT EXISTS status INT DEFAULT 1;
ALTER TABLE fe_app_classify ADD COLUMN IF NOT EXISTS show_flag INT DEFAULT 1;
ALTER TABLE fe_app_classify ADD COLUMN IF NOT EXISTS extend1 VARCHAR(500);
ALTER TABLE fe_app_classify ADD COLUMN IF NOT EXISTS extend2 VARCHAR(500);
ALTER TABLE fe_app_classify ADD COLUMN IF NOT EXISTS extend3 VARCHAR(500);
ALTER TABLE fe_app_classify ADD COLUMN IF NOT EXISTS tenant_id BIGINT DEFAULT 1;

UPDATE fe_app_classify
SET classify_name = COALESCE(classify_name, group_name, title)
WHERE classify_name IS NULL;

UPDATE fe_app_classify
SET classify_code = COALESCE(classify_code, id::VARCHAR)
WHERE classify_code IS NULL;

UPDATE fe_app_classify
SET show_flag = CASE WHEN COALESCE(pc_show, app_show, '1') = '1' THEN 1 ELSE 0 END
WHERE show_flag IS NULL;

UPDATE fe_app_classify
SET status = 1
WHERE status IS NULL;

CREATE INDEX IF NOT EXISTS idx_fe_app_classify_code ON fe_app_classify(classify_code);
CREATE INDEX IF NOT EXISTS idx_fe_app_classify_status ON fe_app_classify(status);
CREATE INDEX IF NOT EXISTS idx_fe_app_classify_show_flag ON fe_app_classify(show_flag);

COMMENT ON COLUMN fe_app_classify.classify_name IS '分类名称';
COMMENT ON COLUMN fe_app_classify.classify_code IS '分类编码';
COMMENT ON COLUMN fe_app_classify.status IS '状态：0-禁用，1-启用';
COMMENT ON COLUMN fe_app_classify.show_flag IS '是否显示：0-隐藏，1-显示';

-- ---------- 应用表字段补齐 ----------
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS app_code VARCHAR(50);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS app_type VARCHAR(50);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS icon VARCHAR(255);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS category_id BIGINT;
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS cover_image VARCHAR(500);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS description VARCHAR(500);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS url VARCHAR(500);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS route_path VARCHAR(255);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS route_name VARCHAR(100);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS component_path VARCHAR(255);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS route_params VARCHAR(500);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS external_url VARCHAR(500);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS open_type VARCHAR(20);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS is_show VARCHAR(10) DEFAULT '1';
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS status VARCHAR(20) DEFAULT 'enabled';
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS install_status VARCHAR(20) DEFAULT 'installed';
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS sort INT DEFAULT 0;
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS background_color VARCHAR(20);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS text_color VARCHAR(20);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS version VARCHAR(50);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS user_ids TEXT;
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS dept_ids TEXT;
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS role_ids TEXT;
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS permission VARCHAR(100);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS app_config TEXT;
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS extend1 VARCHAR(500);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS extend2 VARCHAR(500);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS extend3 VARCHAR(500);
ALTER TABLE fe_app ADD COLUMN IF NOT EXISTS tenant_id BIGINT DEFAULT 1;

UPDATE fe_app
SET app_code = COALESCE(app_code, uuid, id::VARCHAR)
WHERE app_code IS NULL;

UPDATE fe_app
SET app_type = COALESCE(app_type, link_type, 'web')
WHERE app_type IS NULL;

UPDATE fe_app app
SET category_id = classify.id::BIGINT
FROM fe_app_classify classify
WHERE app.category_id IS NULL
  AND app.app_group IS NOT NULL
  AND app.app_group = classify.id::VARCHAR
  AND classify.id::VARCHAR ~ '^[0-9]+$';

UPDATE fe_app
SET description = COALESCE(description, app_noun, app_description)
WHERE description IS NULL;

UPDATE fe_app
SET url = COALESCE(url, link_url)
WHERE url IS NULL;

UPDATE fe_app
SET external_url = COALESCE(external_url, link_url)
WHERE external_url IS NULL;

UPDATE fe_app
SET icon = COALESCE(icon, web_icon, app_icon)
WHERE icon IS NULL;

UPDATE fe_app
SET open_type = COALESCE(open_type, open_mode, 'current')
WHERE open_type IS NULL;

UPDATE fe_app
SET is_show = COALESCE(is_show, app_show_status::VARCHAR, '1')
WHERE is_show IS NULL;

UPDATE fe_app
SET status = COALESCE(status, 'enabled')
WHERE status IS NULL;

UPDATE fe_app
SET install_status = COALESCE(install_status, 'installed')
WHERE install_status IS NULL;

UPDATE fe_app
SET sort = COALESCE(sort, sort_no, 0)
WHERE sort IS NULL;

CREATE INDEX IF NOT EXISTS idx_fe_app_code ON fe_app(app_code);
CREATE INDEX IF NOT EXISTS idx_fe_app_category_id ON fe_app(category_id);
CREATE INDEX IF NOT EXISTS idx_fe_app_status ON fe_app(status);
CREATE INDEX IF NOT EXISTS idx_fe_app_install_status ON fe_app(install_status);
CREATE INDEX IF NOT EXISTS idx_fe_app_sort ON fe_app(sort);

COMMENT ON COLUMN fe_app.app_code IS '应用编码';
COMMENT ON COLUMN fe_app.category_id IS '所属分类ID';
COMMENT ON COLUMN fe_app.status IS '状态：enabled-启用，disabled-禁用';
COMMENT ON COLUMN fe_app.install_status IS '安装状态：installed-已安装，uninstalled-未安装';

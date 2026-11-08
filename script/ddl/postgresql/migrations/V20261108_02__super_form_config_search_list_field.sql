-- 20261108-chenweihua：超级表单配置新增「搜索字段」「列表字段」
-- 两者与折叠字段同源：存的都是主表表单里的控件标题（逗号分隔），
-- 由 SuperFormFieldIndex 翻译成字段 ID 后映射到 formDesign 物理表的 f_<字段ID> 列。
-- 存量配置的这两列均为 NULL，表示列表页只有固定的标题列、搜索只有标题搜索。
ALTER TABLE super_form_config ADD COLUMN IF NOT EXISTS search_field varchar(500);
ALTER TABLE super_form_config ADD COLUMN IF NOT EXISTS list_field varchar(500);

COMMENT ON COLUMN super_form_config.search_field IS '搜索字段：取自主表表单的控件标题列表（逗号分隔）';
COMMENT ON COLUMN super_form_config.list_field IS '列表字段：取自主表表单的控件标题列表（逗号分隔）';

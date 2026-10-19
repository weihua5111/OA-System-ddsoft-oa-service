-- =====================================================================
-- 迁移：system_basic_config 新增 new_tab_default_url 列
-- 日期：20261020
-- 作者：chenweihua
-- 背景：客户端（oa-electron）「新标签页默认URL」设置项需要随基础配置
--       整条存取后端；原表只有 new_tab_default_name，无 URL 列。
-- 影响：仅加列，可空，默认 NULL；老数据不受影响，
--       客户端读取到 NULL/空串时回退内置默认新标签页（应用页面）。
-- 幂等：ADD COLUMN IF NOT EXISTS，可重复执行。
-- =====================================================================

-- 20261020-chenweihua 基础配置表新增「新标签页默认URL」列（varchar(500)，与前端输入上限一致）
ALTER TABLE public.system_basic_config
    ADD COLUMN IF NOT EXISTS new_tab_default_url character varying(500);

COMMENT ON COLUMN public.system_basic_config.new_tab_default_url IS '新标签页默认URL：打开新标签页时访问的地址，NULL或空串回退客户端内置默认页';

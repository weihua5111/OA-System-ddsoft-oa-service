-- 20261007 P3 深审修复：判据 6「快照隔离」。
-- apply_data 只存用户填写的表单值，表单定义（form-create rules）此前按 serviceId 现查，
-- 后台改模板会让历史单展示跟着变。增加 apply_form_content 列把表单定义一并落快照。
-- 用 text 而非 jsonb：快照是 form-create rules 的 JSON 原文，只存不改，不需要 jsonb 的索引能力，
-- 且实体直接用 String 映射，避免 jsonb 与 varchar 的类型转换（联调发现的写入报错）。
ALTER TABLE fe_rsv_order ADD COLUMN IF NOT EXISTS apply_form_content text;

COMMENT ON COLUMN fe_rsv_order.apply_form_content IS '申请表单定义快照（form-create rules JSON 原文），下单时落库，后台改模板不影响存量单';

-- 20261007 联调修复：apply_data 为 jsonb 而实体是 String，MyBatis-Plus 直接写入报
-- 「类型为 jsonb, 但表达式的类型为 character varying」（单测全 mock 未暴露）。
-- 表单快照只需存取原文，统一为 text，与 apply_form_content 口径一致。
ALTER TABLE fe_rsv_order ALTER COLUMN apply_data TYPE text USING apply_data::text;

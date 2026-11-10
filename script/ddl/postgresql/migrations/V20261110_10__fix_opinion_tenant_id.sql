-- 20261110-chenweihua：修复历史审批意见 tenant_id 为 NULL、导致详情页一条意见都查不出来的问题
-- 【问题】fe_wf_opinion.tenant_id 允许为空，insertOpinion 是自定义 INSERT（语句里已包含 tenant_id 列），
--   多租户拦截器 PlusTenantLineHandler.ignoreInsert 看到列已存在就跳过补值，
--   而应用层构造 Opinion 时没赋租户号，于是落库为 NULL。
--   查询时 Multi-Tenant 插件会自动追加 tenant_id = 当前租户，NULL 永远匹配不上，
--   现象是「提交意见成功 → 刷新后意见区仍然是空的」。
-- 【修复】把历史 NULL 统一归到默认租户。本表 tenant_id 是 bigint，
--   默认租户 '000000' 在 bigint 下即 0，与 fe_wf_inst_info 的取值口径一致。
-- 【幂等】只更新 tenant_id IS NULL 的行，正常数据与已修复数据不会被命中。
UPDATE fe_wf_opinion SET tenant_id = 0 WHERE tenant_id IS NULL;

-- ============================================================================
-- 20261107-chenweihua：OKR 目标参与人 / 抄送人
--
-- 背景：
--   OKR 目标需要区分三类人：负责人（唯一，owner_id）、参与人（可多人，能新建 KR）、
--   抄送人（可多人，仅接收通知不参与协作）。协作人表（fe_okr_objective_collaborator）
--   已经表达了「只读参与」，但参与人/抄送人是目标表单上的展示字段，
--   且需要与目标一起一次性读写，用文本列存 JSON 最简，避免再加两张关联表。
--
-- 设计取舍：
--   与 attach_json 同一形态：participant_json / cc_json 存
--   [{"id":"1900000000000000101","name":"张三"}]。
--   id 用字符串承载（雪花 ID 超出 JS 安全整数范围，前端全程按字符串传递）。
--   参与人名单同时是「新建 KR」的写权限依据（负责人 ∪ 参与人），
--   服务层解析该 JSON 后判定，不依赖额外的权限表。
-- ============================================================================

BEGIN;

ALTER TABLE fe_okr_objective ADD COLUMN IF NOT EXISTS participant_json text;
ALTER TABLE fe_okr_objective ADD COLUMN IF NOT EXISTS cc_json text;

COMMENT ON COLUMN fe_okr_objective.participant_json IS '目标参与人 JSON 数组：[{"id":"用户id","name":"姓名"}]，可新建该目标下的 KR';
COMMENT ON COLUMN fe_okr_objective.cc_json IS '目标抄送人 JSON 数组：[{"id":"用户id","name":"姓名"}]，仅接收通知';

COMMIT;

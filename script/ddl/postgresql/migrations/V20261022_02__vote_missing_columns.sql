-- =============================================================================
-- 20261022-chenweihua：vote / vote_user_answer 补齐实表缺失列
--
-- 背景：这两张表是社区模块的老表（del_flag / tenant_code / create_user 风格），
--       而代码是按本仓统一约定写的，运行时必然报「列不存在」：
--         1) VoteMapper.xml 的 Base_Column_List 与 incrementParticipants/decrementParticipants
--            都依赖 vote.current_participants（与 community_activity 同口径的参与人数计数器）；
--         2) VoteUserAnswerMapper.xml 的 4 条语句按软删除过滤/置位 del_flag，
--            而同族的 vote、vote_list 都有 del_flag，只有 vote_user_answer 漏了。
--       判定：表旧（该加列没加）→ 补列，列名与代码保持一致。
--
-- 用 ADD COLUMN IF NOT EXISTS 保证幂等；不改动任何已有数据。
-- =============================================================================

ALTER TABLE vote
    ADD COLUMN IF NOT EXISTS current_participants integer DEFAULT 0;

COMMENT ON COLUMN vote.current_participants IS '当前参与人数（与 community_activity.current_participants 同口径）';

ALTER TABLE vote_user_answer
    ADD COLUMN IF NOT EXISTS del_flag char DEFAULT '0';

COMMENT ON COLUMN vote_user_answer.del_flag IS '删除标志：0正常 1已删除';

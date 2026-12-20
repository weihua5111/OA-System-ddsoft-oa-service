-- ============================================================
-- 会议中心模块旧表清理迁移。
--
-- 【为什么先备份再删】
-- 旧会议表数据用户已明确不再保留，但 DROP 不可逆，先用备份表兜底：
-- 一旦上线后发现代码切换遗漏，仍可从备份恢复会议室主数据。
-- 备份后立即做行数校验，行数不一致说明备份不完整，必须中止删除，
-- 避免拿到残缺的回滚依据还把源表删掉。
--
-- 【幂等约定】
-- 备份表建表带 IF NOT EXISTS，删除全部带 IF EXISTS，重复执行安全。
-- 事务由 Flyway 统一管理，脚本内不写 BEGIN/COMMIT。
-- ============================================================

-- 备份表仅保留会议室主数据作为回滚安全网；清理在验收通过后由 V20261218_03 完成。
CREATE TABLE IF NOT EXISTS oa_meeting_room_bak_20261218_02 AS SELECT * FROM oa_meeting_room;
-- 行数一致才证明备份完整，否则抛异常中止，绝不带着残缺备份继续删表。
DO $$ BEGIN
  IF (SELECT count(*) FROM oa_meeting_room_bak_20261218_02) <> (SELECT count(*) FROM oa_meeting_room) THEN
    RAISE EXCEPTION '会议室备份行数不一致，中止删除';
  END IF;
END $$;

-- 17 张旧表全删（9 张 oa_meeting_* + 8 张 fe_oa_meeting_*）；
-- 全部 IF EXISTS 保证重复执行、或缺表环境下都不会报错。
DROP TABLE IF EXISTS fe_oa_meeting_vote_record, fe_oa_meeting_vote, fe_oa_meeting_signin,
  fe_oa_meeting_share, fe_oa_meeting_reminder, fe_oa_meeting_participant,
  fe_oa_meeting_minutes, fe_oa_meeting,
  oa_meeting_minutes_agenda, oa_meeting_log, oa_meeting_dept_person, oa_meeting_dept,
  oa_meeting_person, oa_meeting_agenda, oa_meeting_minutes, oa_meeting_room, oa_meeting;

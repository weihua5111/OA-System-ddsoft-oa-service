-- =====================================================================
-- 20261002-整改：OA 流程计划（时间/文件/用户）真实落库
-- 前端 flow-setting.vue / demo-mode.vue 使用 /admin/oa/planning/* 系列接口，
-- 原为 404 空接口。现建表 sys_oa_planning 承载三类计划 JSON，杜绝"假保存"。
-- =====================================================================
CREATE TABLE IF NOT EXISTS sys_oa_planning (
    id           BIGSERIAL PRIMARY KEY,
    planning_type VARCHAR(20) NOT NULL,               -- time / file / user
    content      TEXT NOT NULL,                        -- 整条计划的 JSON
    create_time  TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_time  TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    del_flag     CHAR(1) DEFAULT '0'
);

COMMENT ON TABLE sys_oa_planning IS 'OA流程计划（时间计划/文件计划/用户计划）20261002整改';
COMMENT ON COLUMN sys_oa_planning.planning_type IS '计划类型：time-时间计划 file-文件计划 user-用户计划';
COMMENT ON COLUMN sys_oa_planning.content IS '计划内容 JSON';
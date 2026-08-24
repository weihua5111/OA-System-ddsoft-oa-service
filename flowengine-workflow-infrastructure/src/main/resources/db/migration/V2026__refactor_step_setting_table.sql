-- ================================================================
-- 步骤设置表结构重构：按 Tab 分列存储
-- ================================================================
-- 作者：AI Assistant
-- 日期：2026-07-07
-- 说明：将 step_set JSON 字段拆分为独立列，按 Tab 分组存储，提升读取性能和可查询性
-- 数据库：PostgreSQL 18
-- ================================================================

-- 1. 删除旧表（无真实数据，可直接重建）
DROP TABLE IF EXISTS fe_wf_step_setting_old;
ALTER TABLE fe_wf_step_setting RENAME TO fe_wf_step_setting_old;

-- 2. 创建新表，按 Tab 分列存储
CREATE TABLE fe_wf_step_setting (
    -- 基础信息（保留）
    id              BIGSERIAL PRIMARY KEY,
    model_id        VARCHAR(64)  NOT NULL,
    proc_id         VARCHAR(64),
    version         INTEGER      DEFAULT 1,
    del_flag        INTEGER      DEFAULT 0  CHECK (del_flag IN (0, 1)),
    create_by       VARCHAR(64),
    create_time     TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64),
    update_time     TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,

    -- 步骤标识
    step_id         VARCHAR(64)  NOT NULL,

    -- 表单基础
    default_form    VARCHAR(64),
    default_version VARCHAR(32),

    -- 第一个节点标记
    first_step      INTEGER      DEFAULT 0  CHECK (first_step IN (0, 1)),

    -- ===== Tab 1: 基本属性 - 意见框配置（opinion）=====
    opinion_name           VARCHAR(200)   DEFAULT '',
    opinion_tip            VARCHAR(500)   DEFAULT '请输入审批意见',
    opinion_style          VARCHAR(10)    DEFAULT '1',  -- 1=默认 2=简洁 3=卡片

    -- ===== Tab 1: 基本属性 - 基本选项（basic options）=====
    show_quick            INTEGER        DEFAULT 1,   -- boolean stored as int
    show_agree            INTEGER        DEFAULT 1,
    show_evaluate          INTEGER        DEFAULT 0,
    show_feedback_time     INTEGER        DEFAULT 0,
    enable_notice         INTEGER        DEFAULT 0,
    show_custom_label     INTEGER        DEFAULT 0,
    show_process_step_chart INTEGER      DEFAULT 1,
    show_public_att       INTEGER        DEFAULT 1,
    show_opinion_edit     INTEGER        DEFAULT 1,
    backup_opinion_abled  INTEGER        DEFAULT 0,
    show_related_data     INTEGER        DEFAULT 1,
    show_autograph_photo  INTEGER        DEFAULT 1,
    show_start_time       INTEGER        DEFAULT 0,
    show_consume_time     INTEGER        DEFAULT 0,
    show_edit_del_option  INTEGER        DEFAULT 1,
    opinion_position      INTEGER        DEFAULT 0,
    user_select_in_detail INTEGER        DEFAULT 0,
    required_option       INTEGER        DEFAULT 0,
    required_opinion      INTEGER        DEFAULT 0,
    agree_required        INTEGER        DEFAULT 0,
    disagree_required     INTEGER        DEFAULT 0,
    menu_type_id          VARCHAR(64),

    -- ===== Tab 1: 基本属性 - PC步骤条样式（basic style）=====
    pc_step_position      VARCHAR(20)    DEFAULT 'up',  -- up/down/left/right
    pc_step_style         VARCHAR(10)    DEFAULT '1',   -- 1/2/3

    -- ===== Tab 1: 基本属性 - 可见性（visibility）=====
    step_show             VARCHAR(20)    DEFAULT 'allStep',  -- allStep/curStep/assignStep/noAssignStep
    step_att_show         VARCHAR(20)    DEFAULT 'allStep',
    opinion_show          VARCHAR(20)    DEFAULT 'allStep',
    show_step_list        TEXT,                                  -- JSON array of stepIds
    show_att_step_list    TEXT,                                  -- JSON array of stepIds
    show_opinion_step_list TEXT,                                 -- JSON array of stepIds

    -- ===== Tab 1: 基本属性 - 限时设置（timeLimit）=====
    limit_time            INTEGER        DEFAULT 0,   -- 限办时间（小时）
    limit_time_cal_mode   VARCHAR(20)    DEFAULT 'submitTime',  -- submitTime/receiveTime
    reminder_time         INTEGER        DEFAULT 0,   -- 超时提醒提前分钟数
    reminder_number       INTEGER        DEFAULT 0,   -- 提醒次数
    reminder_interval     INTEGER        DEFAULT 0,   -- 提醒间隔（分钟）
    next_step_user        INTEGER        DEFAULT 0,   -- 下一步办理人
    all_step_user         INTEGER        DEFAULT 0,   -- 全部经办人
    flow_sponsor          INTEGER        DEFAULT 0,   -- 发起人
    assign_step_user      INTEGER        DEFAULT 0,   -- 指定步骤办理人
    assign_user           INTEGER        DEFAULT 0,   -- 指定人
    assign_step_user_model TEXT,                                 -- JSON array of stepIds
    assign_user_list      TEXT,                                 -- JSON array of user objects
    week_day_exclude      VARCHAR(50)    DEFAULT '',  -- 逗号分隔的周几(1-7)
    auto_user_list        TEXT,                                 -- JSON array of user objects
    timeout_feedback_user_list TEXT,                            -- JSON array of user objects
    notice_expression     TEXT,
    timeout_notice_expression TEXT,

    -- ===== Tab 1: 基本属性 - 效率评价（efficiencyConfig）=====
    efficiency_config      TEXT,                                 -- JSON array of efficiency rules

    -- ===== Tab 1: 基本属性 - 公共附件权限（publicAttAuthority）=====
    public_att_authority  TEXT,                                 -- JSON object

    -- ===== Tab 1: 基本属性 - 图标设置（stepIconConfig）=====
    icon_type             INTEGER        DEFAULT 1,   -- 1=默认图标 2=自定义图标
    icon_imgurl           VARCHAR(500),                       -- 待办时图标URL
    icon_imgurl2          VARCHAR(500),                       -- 已办时图标URL
    icon_imgurl3          VARCHAR(500),                       -- 进行时图标URL

    -- ===== Tab 2: 按钮配置（buttonConfig）=====
    button_config         TEXT,                                 -- JSON object

    -- ===== Tab 3: 用户设置（userSet / stepUser）=====
    user_config           TEXT,                                 -- JSON object

    -- ===== Tab 4: 表单管理（form）=====
    form_config           TEXT,                                 -- JSON object

    -- ===== Tab 5: 自动化（automation）=====
    automation_config      TEXT,                                 -- JSON object

    -- ===== Tab 6: 附加操作（attachConfig / appendFunConfig）=====
    attach_config         TEXT,                                 -- JSON object

    -- ===== Tab 7: 协同工作（collaboration）=====
    collaboration_config  TEXT,                                 -- JSON object

    -- ===== Tab 8: 存储配置（fileSaveObj / storage）=====
    storage_config        TEXT,                                 -- JSON object

    -- ===== Tab 9: 数据操作（dataOperation）=====
    data_operation_config TEXT,                                 -- JSON array

    -- ===== Tab 10: 数据台账（ledgerConfig）=====
    ledger_config         TEXT,                                 -- JSON object

    -- ===== Tab 11: 联动操作（flowSet / operationSet）=====
    operation_config      TEXT,                                 -- JSON object

    -- ===== Tab 12: 应用看板（kanban）=====
    kanban_config         TEXT,                                 -- JSON object

    -- ===== Tab 13: 拼接设置（splicing）=====
    splicing_config       TEXT                                  -- JSON object
);

-- 3. 创建部分唯一索引（仅对未删除记录生效）
-- 这个索引兼容旧表逻辑，确保 (model_id, step_id) 在 del_flag=0 时唯一
-- 注意：如果索引名已存在（从旧表迁移），先删除
DROP INDEX IF EXISTS uk_step_setting_model_step_active;
CREATE UNIQUE INDEX uk_step_setting_model_step_active
    ON fe_wf_step_setting (model_id, step_id)
    WHERE del_flag = 0;

-- 4. 常规索引（提升按流程查询性能）
CREATE INDEX idx_step_setting_model_id ON fe_wf_step_setting (model_id);
CREATE INDEX idx_step_setting_proc_id  ON fe_wf_step_setting (proc_id);
CREATE INDEX idx_step_setting_del_flag ON fe_wf_step_setting (del_flag);

-- 5. 对常用字段建索引（支持按字段筛选查询）
CREATE INDEX idx_step_setting_opinion_name ON fe_wf_step_setting (opinion_name);
CREATE INDEX idx_step_setting_menu_type   ON fe_wf_step_setting (menu_type_id);

-- 6. 添加注释
COMMENT ON TABLE  fe_wf_step_setting              IS '流程步骤设置表 - 按Tab分列存储';
COMMENT ON COLUMN fe_wf_step_setting.model_id    IS '流程模型ID';
COMMENT ON COLUMN fe_wf_step_setting.step_id     IS '步骤ID';
COMMENT ON COLUMN fe_wf_step_setting.proc_id     IS '流程定义ID';
COMMENT ON COLUMN fe_wf_step_setting.opinion_name IS '自定义意见名称';
COMMENT ON COLUMN fe_wf_step_setting.opinion_tip  IS '意见提示文字';
COMMENT ON COLUMN fe_wf_step_setting.opinion_style IS '意见样式：1=默认 2=简洁 3=卡片';
COMMENT ON COLUMN fe_wf_step_setting.basic_options IS '基本选项开关（冗余列，后续可扩展）';
COMMENT ON COLUMN fe_wf_step_setting.step_show   IS '步骤可见范围：allStep/curStep/assignStep/noAssignStep';
COMMENT ON COLUMN fe_wf_step_setting.limit_time  IS '限办时间（小时），0表示不限时';
COMMENT ON COLUMN fe_wf_step_setting.menu_type_id IS '自定义标签类型ID';
COMMENT ON COLUMN fe_wf_step_setting.icon_type   IS '图标类型：1=默认图标 2=自定义图标';

-- 7. 输出确认
SELECT 'New table fe_wf_step_setting created successfully' AS status;
SELECT COUNT(*) AS old_table_rows FROM fe_wf_step_setting_old;

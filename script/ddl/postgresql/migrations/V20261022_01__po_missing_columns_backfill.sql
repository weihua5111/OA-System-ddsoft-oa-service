-- PO 幽灵列补齐：代码里在用、实表却没有的列，按代码侧列名补上
-- 20261022-chenweihua
--
-- 背景：20261022 用 script/verify-po-table-columns.sh 做全仓「PO ↔ 实表列」体检，
--   扫出 6 张表属于「表落后于代码」——PO 里有这些字段、Mapper 也按这些字段写 SQL，
--   但实表没有对应列，MyBatis-Plus 拼 SELECT / INSERT 时直接报「列不存在」。
--   这 6 张表的其余列与 PO 完全对得上（表里多的只是 tenant_id / create_dept 这类
--   后加的通用列），说明是建表时漏了这几列，不是表被重做过。
--   另一类「表被重做过、代码没跟上」的表不走本脚本，改代码对齐实表。
--
-- 为什么按代码侧的列名补，而不是把代码改成实表的列名：
--   这些列是活代码的写路径真正在用的（voteListMapper.insert / instBackMapper.insert /
--   instUrgeMapper.insert / bouncingFrameMapper.selectList 等），
--   补列能立刻让这些接口恢复，且不改变任何现有行为；改代码反而会让历史数据无处安放。
--
-- 列类型取自 PO 字段的 Java 类型：
--   String → varchar(64)（枚举/短编码类）或 text（长文本类）；
--   Integer → integer；LocalDateTime → timestamp（与本仓其它业务时间列一致，
--   20261020 的时区整改已把全库业务时间列统一成 timestamp without time zone）。
--
-- 幂等：全部 ADD COLUMN IF NOT EXISTS，可重复执行。

-- ========== 一、投票选项表：补单选/多选与数量上下限 ==========
-- choice_type 单选/多选；min/max_choice_num 可选数量上下限；content_str 选项补充说明。
ALTER TABLE vote_list ADD COLUMN IF NOT EXISTS choice_type varchar(64);
ALTER TABLE vote_list ADD COLUMN IF NOT EXISTS min_choice_num integer;
ALTER TABLE vote_list ADD COLUMN IF NOT EXISTS max_choice_num integer;
ALTER TABLE vote_list ADD COLUMN IF NOT EXISTS content_str text;

-- ========== 二、工具模块三表：补排序与用户类型 ==========
-- 弹窗配置与标签页都有「排序」语义（列表按 sort 升序），足迹表有 user_type 区分访问者类型。
ALTER TABLE fe_tool_bouncing_frame ADD COLUMN IF NOT EXISTS sort integer;
ALTER TABLE fe_tool_footprint ADD COLUMN IF NOT EXISTS user_type varchar(64);
ALTER TABLE fe_tool_tabs ADD COLUMN IF NOT EXISTS sort integer;

-- ========== 三、工作流：退回记录与催办记录 ==========
-- 退回记录：退回意见、退回类型、发起/接收人姓名、创建时间。
ALTER TABLE fe_wf_inst_back ADD COLUMN IF NOT EXISTS opinion text;
ALTER TABLE fe_wf_inst_back ADD COLUMN IF NOT EXISTS back_type integer;
ALTER TABLE fe_wf_inst_back ADD COLUMN IF NOT EXISTS from_user_name varchar(64);
ALTER TABLE fe_wf_inst_back ADD COLUMN IF NOT EXISTS to_user_name varchar(64);
ALTER TABLE fe_wf_inst_back ADD COLUMN IF NOT EXISTS create_time timestamp;

-- 催办记录：创建时间、逻辑删除标志。
-- del_flag 给 DEFAULT 0：@TableLogic 的查询条件是 del_flag = 0，
--   列若为 NULL 则历史行会被逻辑删除条件过滤掉，补默认值可避免出现「插得进、查不到」。
ALTER TABLE fe_wf_inst_urge ADD COLUMN IF NOT EXISTS create_time timestamp;
ALTER TABLE fe_wf_inst_urge ADD COLUMN IF NOT EXISTS del_flag integer DEFAULT 0;

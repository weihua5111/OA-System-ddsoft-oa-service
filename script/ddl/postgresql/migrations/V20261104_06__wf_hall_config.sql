-- ============================================================================
-- 20261104-chenweihua 流程「使用帮助（办事指南）」配置表 fe_wf_hall_config
--
-- 依赖：无（全新表，不引用任何既有表的外键）
-- 被依赖：org.flowengine.workflow.infrastructure.workflow.persistence.FlowHallConfigPO
-- 约束：一个流程定义（definition_id）在同一租户下只允许一条未删除记录，
--       由下方部分唯一索引 uq_fe_wf_hall_config_def 保证
--
-- 为什么要一张新表：hall-config 页面此前整份配置存浏览器 localStorage，
-- 换机器/换浏览器即丢失，且办事大厅的其他用户永远看不到管理员配的内容。
--
-- 为什么是「标量列 + 分组 JSONB」混合、而不是拆成十几张子表：
-- 这份数据是一个按 definition_id 整体读取、整体保存的文档型聚合，
-- 每一个数组（材料/条件/FAQ…）都不会被单独检索，也没有跨流程查询需求。
-- 拆表会把一次 UPSERT 变成「先删后批量插」的多趟往返，还得为每张子表
-- 各配一套 PO/Mapper/Repository，收益为零。
-- 反过来，能单独看懂、运维可能要手改的文案（标题、评分、咨询人、各区块标题）
-- 一律保留为真实列，不让它们埋进一个大 JSON 里。
--
-- 为什么所有业务列都 NOT NULL：
-- MyBatis-Plus 默认的插入/更新字段策略是 NOT_NULL —— 实体里为 null 的字段
-- 会被整列省略，于是「用户把咨询人清空」这种写回会静默失效。
-- 本表所有列都 NOT NULL 且应用层写入前统一把 null 归一为 ''/0/[]/{} ，
-- 参与写入的列永远不为 null，既不需要 updateStrategy=ALWAYS，
-- 也不用担心自定义 TypeHandler 收到 null 时因缺 jdbcType 而抛异常。
-- 默认值只是给手工 SQL 兜底，真实默认文案仍由前端 config.ts 提供。
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.fe_wf_hall_config
(
    id                 bigint            NOT NULL,
    definition_id      character varying(64)   NOT NULL,
    tenant_id          character varying(20)   NOT NULL DEFAULT '000000'::character varying,

    -- ---------------------- 头部 ----------------------
    title              character varying(500)  NOT NULL DEFAULT ''::character varying,
    tags               jsonb                   NOT NULL DEFAULT '[]'::jsonb,
    meta_fields        jsonb                   NOT NULL DEFAULT '[]'::jsonb,
    score              numeric(3, 1)           NOT NULL DEFAULT 0,
    score_label        character varying(500)  NOT NULL DEFAULT ''::character varying,

    -- ---------------------- 锚点导航 ----------------------
    tabs               jsonb                   NOT NULL DEFAULT '[]'::jsonb,

    -- ---------------------- 区块标题 ----------------------
    basic_info         text                    NOT NULL DEFAULT ''::text,
    process_steps      jsonb                   NOT NULL DEFAULT '[]'::jsonb,
    materials_title    character varying(500)  NOT NULL DEFAULT ''::character varying,
    material_headers   jsonb                   NOT NULL DEFAULT '{}'::jsonb,
    materials          jsonb                   NOT NULL DEFAULT '[]'::jsonb,
    conditions_title   character varying(500)  NOT NULL DEFAULT ''::character varying,
    conditions_enabled boolean                 NOT NULL DEFAULT true,
    conditions         jsonb                   NOT NULL DEFAULT '[]'::jsonb,
    fee_title          character varying(500)  NOT NULL DEFAULT ''::character varying,
    fees               jsonb                   NOT NULL DEFAULT '[]'::jsonb,
    basis_title        character varying(500)  NOT NULL DEFAULT ''::character varying,
    basis_rows         jsonb                   NOT NULL DEFAULT '[]'::jsonb,
    location_title     character varying(500)  NOT NULL DEFAULT ''::character varying,
    locations          jsonb                   NOT NULL DEFAULT '[]'::jsonb,
    faqs               jsonb                   NOT NULL DEFAULT '[]'::jsonb,

    -- ---------------------- 底部按钮与咨询人 ----------------------
    footer_buttons     jsonb                   NOT NULL DEFAULT '{}'::jsonb,
    consult_user_id    character varying(64)   NOT NULL DEFAULT ''::character varying,
    consult_user_name  character varying(200)  NOT NULL DEFAULT ''::character varying,

    -- ---------------------- 审计字段（与 workflow 域既有表一致） ----------------------
    del_flag           integer                 NOT NULL DEFAULT 0,
    create_by          character varying(64),
    create_time        timestamp,
    update_by          character varying(64),
    update_time        timestamp,

    CONSTRAINT pk_fe_wf_hall_config PRIMARY KEY (id)
);

COMMENT ON TABLE public.fe_wf_hall_config IS '流程使用帮助（办事指南）页面配置，按流程定义整体读写';
COMMENT ON COLUMN public.fe_wf_hall_config.id IS '主键，雪花算法';
COMMENT ON COLUMN public.fe_wf_hall_config.definition_id IS '流程定义ID，对应 fe_wf_model.definition_id';
COMMENT ON COLUMN public.fe_wf_hall_config.tenant_id IS '租户编号；PO 不声明该字段，由租户拦截器自动写入与过滤';
COMMENT ON COLUMN public.fe_wf_hall_config.title IS '事项标题';
COMMENT ON COLUMN public.fe_wf_hall_config.tags IS '标签文案数组 ["一窗受理","即时办结"]';
COMMENT ON COLUMN public.fe_wf_hall_config.meta_fields IS '头部键值项数组 [{key,label,value,color,required}]';
COMMENT ON COLUMN public.fe_wf_hall_config.score IS '综合评分，0-10，一位小数';
COMMENT ON COLUMN public.fe_wf_hall_config.score_label IS '评分旁说明文案，如「328 人综合评分」';
COMMENT ON COLUMN public.fe_wf_hall_config.tabs IS '锚点导航数组 [{key,label,blockTitle,enabled}]，enabled 控制区块显隐与导航项';
COMMENT ON COLUMN public.fe_wf_hall_config.basic_info IS '基本情况富文本 HTML';
COMMENT ON COLUMN public.fe_wf_hall_config.process_steps IS '办理流程步骤数组 [{id,index,name,desc}]';
COMMENT ON COLUMN public.fe_wf_hall_config.materials_title IS '申请材料区块标题';
COMMENT ON COLUMN public.fe_wf_hall_config.material_headers IS '申请材料表头文案对象 {index,name,type,copies,necessity,action}';
COMMENT ON COLUMN public.fe_wf_hall_config.materials IS '申请材料行数组 [{id,name,type,copies,necessity,attachment}]';
COMMENT ON COLUMN public.fe_wf_hall_config.conditions_title IS '受理条件区块标题';
COMMENT ON COLUMN public.fe_wf_hall_config.conditions_enabled IS '是否同时显示办理条件与办理材料';
COMMENT ON COLUMN public.fe_wf_hall_config.conditions IS '受理条件条目数组 [{id,text}]';
COMMENT ON COLUMN public.fe_wf_hall_config.fee_title IS '收费区块标题';
COMMENT ON COLUMN public.fe_wf_hall_config.fees IS '收费条目数组 [{id,text}]';
COMMENT ON COLUMN public.fe_wf_hall_config.basis_title IS '设定依据区块标题';
COMMENT ON COLUMN public.fe_wf_hall_config.basis_rows IS '设定依据数组 [{id,name,linkType,attachment,url}]';
COMMENT ON COLUMN public.fe_wf_hall_config.location_title IS '办理地点区块标题';
COMMENT ON COLUMN public.fe_wf_hall_config.locations IS '办理地点数组 [{id,text}]，text 可多行，首行为地址、其余为办公时间';
COMMENT ON COLUMN public.fe_wf_hall_config.faqs IS '常见问题数组 [{id,q,a}]';
COMMENT ON COLUMN public.fe_wf_hall_config.footer_buttons IS '底部按钮文案对象 {fav,share,consult,viewGuide,apply}，每项 {label}';
COMMENT ON COLUMN public.fe_wf_hall_config.consult_user_id IS '咨询按钮绑定的用户ID，空串表示未绑定（未绑定时点击咨询走用户选择器）';
COMMENT ON COLUMN public.fe_wf_hall_config.consult_user_name IS '咨询按钮绑定的用户姓名，冗余存储避免展示时再查用户表';
COMMENT ON COLUMN public.fe_wf_hall_config.del_flag IS '删除标志：0-正常，1-已删除';
COMMENT ON COLUMN public.fe_wf_hall_config.create_by IS '创建人';
COMMENT ON COLUMN public.fe_wf_hall_config.create_time IS '创建时间';
COMMENT ON COLUMN public.fe_wf_hall_config.update_by IS '更新人';
COMMENT ON COLUMN public.fe_wf_hall_config.update_time IS '更新时间';

-- 一个流程一条配置。用部分唯一索引（带 WHERE del_flag = 0）而不是表级 UNIQUE：
-- 逻辑删除的历史行要能继续留在表里，同时它也是唯一的查询路径
-- （WHERE tenant_id = ? AND definition_id = ?），无需再建普通索引。
CREATE UNIQUE INDEX IF NOT EXISTS uq_fe_wf_hall_config_def
    ON public.fe_wf_hall_config (tenant_id, definition_id)
    WHERE del_flag = 0;

-- ============================================================
-- IM 消息已读回执落库（新开表，不改动任何既有表结构）
-- 说明：
--   1. 为什么是新表而不是复用 im_msg_read_record：
--      im_msg_read_record.msg_id 是 int8(bigint)，而 im_message.id 是 varchar(64)
--      （雪花/UUID 字符串），两者类型不兼容；且该表 0 行、无任何业务代码引用。
--      改它的列类型要动生产库结构，风险高于收益。
--      原作者在 ImReadRecordService 的 javadoc 里记录过同样的判断，
--      当时改用 Redis 承载（30 天 TTL）。
--      本次目标是把回执「落库」，所以按 im_message.id 的真实类型另建一张表，
--      纯新增、不动存量表结构，零数据迁移风险。
--   2. Redis 保留：继续作为读缓存，并沿用 30 天 TTL 的过期清理语义。
--      读取时以数据库为准，数据库没有的再回退 Redis（兼容迁移期历史数据）。
--   3. tenant_id 由全局租户插件填充，实现无需声明。
-- ============================================================

-- ---------- 1. 表结构 ----------
CREATE TABLE public.im_message_read_receipt (
    id bigint NOT NULL,
    msg_id character varying(64) NOT NULL,
    user_id bigint NOT NULL,
    user_name character varying(100) DEFAULT ''::character varying,
    user_avatar character varying(500) DEFAULT ''::character varying,
    read_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    create_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    tenant_id character varying(20) DEFAULT '000000'::character varying NOT NULL
);
CREATE SEQUENCE public.im_message_read_receipt_id_seq START WITH 1 INCREMENT BY 1 NO MINVALUE NO MAXVALUE CACHE 1;
ALTER SEQUENCE public.im_message_read_receipt_id_seq OWNED BY public.im_message_read_receipt.id;
ALTER TABLE ONLY public.im_message_read_receipt ALTER COLUMN id SET DEFAULT nextval('public.im_message_read_receipt_id_seq'::regclass);
ALTER TABLE ONLY public.im_message_read_receipt ADD CONSTRAINT im_message_read_receipt_pkey PRIMARY KEY (id);

-- ---------- 2. 索引 ----------
-- 同一消息同一用户只留一条：recordRead 天然幂等，重复标记只更新 read_time
CREATE UNIQUE INDEX uk_im_message_read_receipt ON public.im_message_read_receipt (msg_id, user_id);
-- 按消息批量查已读人（listReadersBatch 的主路径）
CREATE INDEX idx_im_message_read_receipt_msg ON public.im_message_read_receipt (msg_id);
CREATE INDEX idx_im_message_read_receipt_tenant_id ON public.im_message_read_receipt (tenant_id);

-- ============================================================
-- 附：历史遗留表 im_msg_read_record
--   该表 msg_id 为 int8，与当前 im_message.id(varchar64) 类型不兼容，
--   一直是 0 行且无代码引用。保留不删（删除属于破坏性操作，需另行确认），
--   后续确认无回滚需求后可直接 DROP。
-- ============================================================

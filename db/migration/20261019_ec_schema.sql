-- ============================================================
-- oa-electron 客户端用户级记录表（ec_ 前缀）
-- 说明：id 使用数据库序列自增，对应实体 @TableId(type = IdType.AUTO)
--       tenant_id 由全局租户插件填充，实体无需声明
-- ============================================================

-- ---------- 1. 书签 ----------
CREATE TABLE public.ec_bookmark (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    title character varying(200) NOT NULL,
    url character varying(2000) NOT NULL,
    sort_no integer DEFAULT 0,
    create_by character varying(64) DEFAULT ''::character varying,
    create_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    update_by character varying(64) DEFAULT ''::character varying,
    update_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    del_flag smallint DEFAULT 0,
    tenant_id character varying(20) DEFAULT '000000'::character varying NOT NULL
);
CREATE SEQUENCE public.ec_bookmark_id_seq START WITH 1 INCREMENT BY 1 NO MINVALUE NO MAXVALUE CACHE 1;
ALTER SEQUENCE public.ec_bookmark_id_seq OWNED BY public.ec_bookmark.id;
ALTER TABLE ONLY public.ec_bookmark ALTER COLUMN id SET DEFAULT nextval('public.ec_bookmark_id_seq'::regclass);
ALTER TABLE ONLY public.ec_bookmark ADD CONSTRAINT ec_bookmark_pkey PRIMARY KEY (id);
CREATE INDEX idx_ec_bookmark_user ON public.ec_bookmark (user_id, sort_no);

-- ---------- 2. 浏览历史 ----------
CREATE TABLE public.ec_browse_history (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    title character varying(500),
    url character varying(2000) NOT NULL,
    visit_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    create_by character varying(64) DEFAULT ''::character varying,
    create_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    update_by character varying(64) DEFAULT ''::character varying,
    update_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    del_flag smallint DEFAULT 0,
    tenant_id character varying(20) DEFAULT '000000'::character varying NOT NULL
);
CREATE SEQUENCE public.ec_browse_history_id_seq START WITH 1 INCREMENT BY 1 NO MINVALUE NO MAXVALUE CACHE 1;
ALTER SEQUENCE public.ec_browse_history_id_seq OWNED BY public.ec_browse_history.id;
ALTER TABLE ONLY public.ec_browse_history ALTER COLUMN id SET DEFAULT nextval('public.ec_browse_history_id_seq'::regclass);
ALTER TABLE ONLY public.ec_browse_history ADD CONSTRAINT ec_browse_history_pkey PRIMARY KEY (id);
CREATE INDEX idx_ec_browse_history_user_time ON public.ec_browse_history (user_id, visit_time DESC);

-- ---------- 3. 下载记录 ----------
CREATE TABLE public.ec_download (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    name character varying(500) NOT NULL,
    url character varying(2000) NOT NULL,
    status character varying(20) DEFAULT 'downloading'::character varying,
    progress integer DEFAULT 0,
    create_by character varying(64) DEFAULT ''::character varying,
    create_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    update_by character varying(64) DEFAULT ''::character varying,
    update_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    del_flag smallint DEFAULT 0,
    tenant_id character varying(20) DEFAULT '000000'::character varying NOT NULL
);
CREATE SEQUENCE public.ec_download_id_seq START WITH 1 INCREMENT BY 1 NO MINVALUE NO MAXVALUE CACHE 1;
ALTER SEQUENCE public.ec_download_id_seq OWNED BY public.ec_download.id;
ALTER TABLE ONLY public.ec_download ALTER COLUMN id SET DEFAULT nextval('public.ec_download_id_seq'::regclass);
ALTER TABLE ONLY public.ec_download ADD CONSTRAINT ec_download_pkey PRIMARY KEY (id);
CREATE INDEX idx_ec_download_user ON public.ec_download (user_id, create_time DESC);

-- ---------- 4. 录音记录 ----------
CREATE TABLE public.ec_audio_record (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    name character varying(500) NOT NULL,
    path character varying(2000) NOT NULL,
    duration integer DEFAULT 0,
    size bigint DEFAULT 0,
    storage_type character varying(20) DEFAULT 'local'::character varying,
    create_by character varying(64) DEFAULT ''::character varying,
    create_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    update_by character varying(64) DEFAULT ''::character varying,
    update_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    del_flag smallint DEFAULT 0,
    tenant_id character varying(20) DEFAULT '000000'::character varying NOT NULL
);
CREATE SEQUENCE public.ec_audio_record_id_seq START WITH 1 INCREMENT BY 1 NO MINVALUE NO MAXVALUE CACHE 1;
ALTER SEQUENCE public.ec_audio_record_id_seq OWNED BY public.ec_audio_record.id;
ALTER TABLE ONLY public.ec_audio_record ALTER COLUMN id SET DEFAULT nextval('public.ec_audio_record_id_seq'::regclass);
ALTER TABLE ONLY public.ec_audio_record ADD CONSTRAINT ec_audio_record_pkey PRIMARY KEY (id);
CREATE INDEX idx_ec_audio_record_user ON public.ec_audio_record (user_id, create_time DESC);

-- ---------- 5. 访问监控日志 ----------
CREATE TABLE public.ec_access_monitor_log (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    config_id bigint,
    source character varying(20) DEFAULT 'renderer'::character varying,
    url character varying(2000) NOT NULL,
    website_name character varying(500),
    visitor character varying(100),
    visit_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    keywords text,
    threat_type character varying(50),
    reason character varying(1000),
    user_action character varying(20),
    create_by character varying(64) DEFAULT ''::character varying,
    create_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    update_by character varying(64) DEFAULT ''::character varying,
    update_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    del_flag smallint DEFAULT 0,
    tenant_id character varying(20) DEFAULT '000000'::character varying NOT NULL
);
CREATE SEQUENCE public.ec_access_monitor_log_id_seq START WITH 1 INCREMENT BY 1 NO MINVALUE NO MAXVALUE CACHE 1;
ALTER SEQUENCE public.ec_access_monitor_log_id_seq OWNED BY public.ec_access_monitor_log.id;
ALTER TABLE ONLY public.ec_access_monitor_log ALTER COLUMN id SET DEFAULT nextval('public.ec_access_monitor_log_id_seq'::regclass);
ALTER TABLE ONLY public.ec_access_monitor_log ADD CONSTRAINT ec_access_monitor_log_pkey PRIMARY KEY (id);
CREATE INDEX idx_ec_aml_user_time ON public.ec_access_monitor_log (user_id, visit_time DESC);
CREATE INDEX idx_ec_aml_threat ON public.ec_access_monitor_log (threat_type, visit_time DESC);

-- ---------- 6. 用户锁屏 ----------
CREATE TABLE public.ec_user_lock (
    id bigint NOT NULL,
    user_id bigint NOT NULL,
    password_hash character varying(200),
    is_lock smallint DEFAULT 0,
    fail_count integer DEFAULT 0,
    last_fail_time timestamp(6) without time zone,
    create_by character varying(64) DEFAULT ''::character varying,
    create_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    update_by character varying(64) DEFAULT ''::character varying,
    update_time timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    del_flag smallint DEFAULT 0,
    tenant_id character varying(20) DEFAULT '000000'::character varying NOT NULL
);
CREATE SEQUENCE public.ec_user_lock_id_seq START WITH 1 INCREMENT BY 1 NO MINVALUE NO MAXVALUE CACHE 1;
ALTER SEQUENCE public.ec_user_lock_id_seq OWNED BY public.ec_user_lock.id;
ALTER TABLE ONLY public.ec_user_lock ALTER COLUMN id SET DEFAULT nextval('public.ec_user_lock_id_seq'::regclass);
ALTER TABLE ONLY public.ec_user_lock ADD CONSTRAINT ec_user_lock_pkey PRIMARY KEY (id);
CREATE UNIQUE INDEX uk_ec_user_lock_user ON public.ec_user_lock (user_id, tenant_id);

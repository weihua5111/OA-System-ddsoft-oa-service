-- ============================================
-- 用户扩展信息表 SQL脚本 (PostgreSQL)
-- 生成日期: 2026-04-01
-- 说明: 参照旧OA jeespring-framework 用户扩展信息
-- ============================================

-- ----------------------------
-- 用户扩展信息表
-- ----------------------------
DROP TABLE IF EXISTS sys_user_job_info CASCADE;
CREATE TABLE sys_user_job_info (
    id              BIGINT PRIMARY KEY,
    user_id         BIGINT NOT NULL DEFAULT 0,
    employee_no     VARCHAR(50) DEFAULT ''::VARCHAR,
    entry_date      TIMESTAMP WITHOUT TIME ZONE,
    contract_start  TIMESTAMP WITHOUT TIME ZONE,
    contract_end    TIMESTAMP WITHOUT TIME ZONE,
    probation_months INTEGER DEFAULT 3,
    probation_end   TIMESTAMP WITHOUT TIME ZONE,
    regular_date    TIMESTAMP WITHOUT TIME ZONE,
    leave_date      TIMESTAMP WITHOUT TIME ZONE,
    office_id       BIGINT,
    office_name     VARCHAR(100) DEFAULT ''::VARCHAR,
    position_id     BIGINT,
    position_name   VARCHAR(100) DEFAULT ''::VARCHAR,
    job_level       VARCHAR(50) DEFAULT ''::VARCHAR,
    work_city       VARCHAR(100) DEFAULT ''::VARCHAR,
    work_address    VARCHAR(500) DEFAULT ''::VARCHAR,
    work_phone      VARCHAR(20) DEFAULT ''::VARCHAR,
    emp_status      VARCHAR(2) DEFAULT '1'::VARCHAR,
    del_flag        VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark          VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_user_job_info IS '用户职位信息表';
COMMENT ON COLUMN sys_user_job_info.emp_status IS '员工状态（1=试用期，2=正式，3=离职，4=退休）';

CREATE SEQUENCE IF NOT EXISTS seq_sys_user_job_info START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_user_job_info ALTER COLUMN id SET DEFAULT nextval('seq_sys_user_job_info'::regclass);

CREATE INDEX IF NOT EXISTS idx_sys_user_job_user_id ON sys_user_job_info(user_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_job_del_flag ON sys_user_job_info(del_flag);

-- ----------------------------
-- 用户学历信息表
-- ----------------------------
DROP TABLE IF EXISTS sys_user_degree CASCADE;
CREATE TABLE sys_user_degree (
    id              BIGINT PRIMARY KEY,
    user_id         BIGINT NOT NULL DEFAULT 0,
    school_name     VARCHAR(200) DEFAULT ''::VARCHAR,
    education       VARCHAR(50) DEFAULT ''::VARCHAR,
    major           VARCHAR(100) DEFAULT ''::VARCHAR,
    degree_type     VARCHAR(50) DEFAULT ''::VARCHAR,
    entrance_date   TIMESTAMP WITHOUT TIME ZONE,
    graduation_date TIMESTAMP WITHOUT TIME ZONE,
    is_highest      VARCHAR(2) DEFAULT '0'::VARCHAR,
    certificate_no  VARCHAR(100) DEFAULT ''::VARCHAR,
    del_flag        VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark          VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_user_degree IS '用户学历信息表';
COMMENT ON COLUMN sys_user_degree.is_highest IS '是否最高学历（0=否，1=是）';

CREATE SEQUENCE IF NOT EXISTS seq_sys_user_degree START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_user_degree ALTER COLUMN id SET DEFAULT nextval('seq_sys_user_degree'::regclass);

CREATE INDEX IF NOT EXISTS idx_sys_user_degree_user_id ON sys_user_degree(user_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_degree_del_flag ON sys_user_degree(del_flag);

-- ----------------------------
-- 用户联系人信息表
-- ----------------------------
DROP TABLE IF EXISTS sys_user_contact CASCADE;
CREATE TABLE sys_user_contact (
    id              BIGINT PRIMARY KEY,
    user_id         BIGINT NOT NULL DEFAULT 0,
    relation        VARCHAR(50) DEFAULT ''::VARCHAR,
    contact_name    VARCHAR(100) DEFAULT ''::VARCHAR,
    phone           VARCHAR(20) DEFAULT ''::VARCHAR,
    email           VARCHAR(100) DEFAULT ''::VARCHAR,
    work_unit       VARCHAR(200) DEFAULT ''::VARCHAR,
    job_position    VARCHAR(100) DEFAULT ''::VARCHAR,
    is_emergency    VARCHAR(2) DEFAULT '0'::VARCHAR,
    del_flag        VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark          VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_user_contact IS '用户联系人信息表';
COMMENT ON COLUMN sys_user_contact.is_emergency IS '是否紧急联系人（0=否，1=是）';

CREATE SEQUENCE IF NOT EXISTS seq_sys_user_contact START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_user_contact ALTER COLUMN id SET DEFAULT nextval('seq_sys_user_contact'::regclass);

CREATE INDEX IF NOT EXISTS idx_sys_user_contact_user_id ON sys_user_contact(user_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_contact_del_flag ON sys_user_contact(del_flag);

-- ----------------------------
-- 用户扩展信息主表
-- ----------------------------
DROP TABLE IF EXISTS sys_user_extension CASCADE;
CREATE TABLE sys_user_extension (
    id              BIGINT PRIMARY KEY,
    user_id         BIGINT NOT NULL DEFAULT 0,
    birth_date      TIMESTAMP WITHOUT TIME ZONE,
    gender          VARCHAR(2) DEFAULT ''::VARCHAR,
    nation          VARCHAR(50) DEFAULT ''::VARCHAR,
    native_place    VARCHAR(200) DEFAULT ''::VARCHAR,
    birth_place     VARCHAR(200) DEFAULT ''::VARCHAR,
    id_card         VARCHAR(18) DEFAULT ''::VARCHAR,
    id_card_address VARCHAR(500) DEFAULT ''::VARCHAR,
    political       VARCHAR(50) DEFAULT ''::VARCHAR,
    marital_status  VARCHAR(20) DEFAULT ''::VARCHAR,
    blood_type      VARCHAR(10) DEFAULT ''::VARCHAR,
    height          INTEGER,
    weight          INTEGER,
    health_status   VARCHAR(50) DEFAULT ''::VARCHAR,
    hobby           VARCHAR(500) DEFAULT ''::VARCHAR,
    specialty       VARCHAR(500) DEFAULT ''::VARCHAR,
    language        VARCHAR(200) DEFAULT ''::VARCHAR,
    emergency_contact VARCHAR(100) DEFAULT ''::VARCHAR,
    emergency_phone VARCHAR(20) DEFAULT ''::VARCHAR,
    live_address    VARCHAR(500) DEFAULT ''::VARCHAR,
    del_flag        VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark          VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_user_extension IS '用户扩展信息表';
COMMENT ON COLUMN sys_user_extension.political IS '政治面貌';

CREATE SEQUENCE IF NOT EXISTS seq_sys_user_extension START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_user_extension ALTER COLUMN id SET DEFAULT nextval('seq_sys_user_extension'::regclass);

CREATE INDEX IF NOT EXISTS idx_sys_user_extension_user_id ON sys_user_extension(user_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_extension_del_flag ON sys_user_extension(del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_user_extension_id_card ON sys_user_extension(id_card);

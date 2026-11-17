-- ============================================================================
-- V20261116_41 伙伴关系管理 · 05 卷机会服务与治理域：专项族 portal 学习基础 2 表
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   05 卷 §5.6（伙伴门户）+ 附录 A.100.14（PortalCourse / PortalEnrollment）。
-- 真源：oa-web src/views/partner/demo/portal.ts（ptdb.courses / ptdb.enrollments）。
-- 口径与 V20261116_40 完全一致（varchar 审计 / 幂等 DDL）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 2 新表：
--   fe_partner_portal_course      门户课程目录（只读_catalog_，6 门课种子；培训报名/闸门引用）
--   fe_partner_portal_enrollment  课程报名（报名 → 学习推进 +25% → 满 100% 自动结业颁证）
--
-- 关键裁决（详见 05 卷实现状态节 §5.13）：
--   * 课程目录是全局静态 catalog（无 partner 归属），种子 6 门课逐字搬 demo courseSeed；
--     固定 id 9101–9106 对应 cs01–cs06，合规课 CMP-401（cs05）按 code 识别（不硬编码 id）。
--   * 报名是伙伴自助交易数据（partner_id 归属），不补业务种子（运行期报名产生）；
--     列表按 partnerId 身份裁剪（门户只看到自己的报名）。
--   * enrolled_at/completed_at/cert_valid_to 是 date 列（demo 日期粒度 yyyy-MM-dd），
--     实体对外 yyyy-MM-dd 文本，PO LocalDate 落库。
--   * 学习过期（报名超 COURSE_VALID_DAYS=90 天未完成）/证书有效期（CERT_VALID_DAYS=365 天）
--     由后端按 demo 同套常量算；progress 每次 +25，满 100 自动结业并颁证。
--   * certNo = CERT-{课程 code}-{年}-{雪花 id}（demo seq 尾 4 位仅演示态，后端雪花保唯一）。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、门户课程目录 fe_partner_portal_course（portal.ts PortalCourse）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_portal_course (
    id              bigint        NOT NULL,
    code            varchar(32)   NOT NULL,
    title           varchar(200)  NOT NULL,
    category        varchar(16)   NOT NULL,
    hours           integer       NOT NULL DEFAULT 0,
    required        boolean       NOT NULL DEFAULT false,
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_portal_course PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_portal_course IS '门户课程目录（05 卷 §5.6 专项族 portal，portal.ts PortalCourse；只读 catalog，6 门课种子）';
COMMENT ON COLUMN fe_partner_portal_course.code IS '课程编号（PRD-101 等；合规课 CMP-401 按 code 识别）';
COMMENT ON COLUMN fe_partner_portal_course.category IS '课程分类：产品/销售/实施/合规（demo 中文标签直接落库）';
COMMENT ON COLUMN fe_partner_portal_course.hours IS '课时';
COMMENT ON COLUMN fe_partner_portal_course.required IS '是否必修（金牌门禁统计必修有效结业门数）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_portal_course_code ON fe_partner_portal_course (code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_course_category ON fe_partner_portal_course (del_flag, category);

-- 课程目录种子（逐字搬 demo courseSeed；固定 id 9101–9106 ↔ cs01–cs06，幂等 ON CONFLICT DO NOTHING）
INSERT INTO fe_partner_portal_course (id, code, title, category, hours, required, del_flag, tenant_id, version, create_by, create_time)
VALUES
    (9101, 'PRD-101', '电气件产品线与选型',     '产品', 4, true,  '0', '000000', 0, 'system', CURRENT_TIMESTAMP),
    (9102, 'PRD-102', '智能仪表配置与调试',     '产品', 6, false, '0', '000000', 0, 'system', CURRENT_TIMESTAMP),
    (9103, 'SAL-201', '渠道销售与报价规范',     '销售', 3, true,  '0', '000000', 0, 'system', CURRENT_TIMESTAMP),
    (9104, 'IMP-301', '联合交付实施方法论',     '实施', 8, false, '0', '000000', 0, 'system', CURRENT_TIMESTAMP),
    (9105, 'CMP-401', '合规与反商业贿赂',       '合规', 2, true,  '0', '000000', 0, 'system', CURRENT_TIMESTAMP),
    (9106, 'SAL-202', '返利政策与对账实务',     '销售', 3, false, '0', '000000', 0, 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;


-- ----------------------------------------------------------------------------
-- 二、课程报名 fe_partner_portal_enrollment（portal.ts PortalEnrollment）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_portal_enrollment (
    id              bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    course_id       bigint        NOT NULL,
    status          varchar(16)   NOT NULL DEFAULT 'enrolled',
    progress        integer       NOT NULL DEFAULT 0,
    enrolled_at     date          NOT NULL,
    completed_at    date,
    cert_no         varchar(64),
    cert_valid_to   date,
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_portal_enrollment PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_portal_enrollment IS '课程报名（05 卷 §5.6 专项族 portal，portal.ts PortalEnrollment；伙伴自助，按 partnerId 身份裁剪）';
COMMENT ON COLUMN fe_partner_portal_enrollment.partner_id IS '伙伴主档 id（门户身份裁剪：列表/报名按当前门户伙伴）';
COMMENT ON COLUMN fe_partner_portal_enrollment.course_id IS '课程目录 id（报名校验课程存在）';
COMMENT ON COLUMN fe_partner_portal_enrollment.status IS 'enrollment_status：enrolled 学习中 / completed 已结业 / expired 已过期';
COMMENT ON COLUMN fe_partner_portal_enrollment.progress IS '学习进度 0–100（每次推进 +25，满 100 自动结业）';
COMMENT ON COLUMN fe_partner_portal_enrollment.enrolled_at IS '报名日期 yyyy-MM-dd（学习过期判定起点，超 90 天未完成即过期）';
COMMENT ON COLUMN fe_partner_portal_enrollment.completed_at IS '结业日期 yyyy-MM-dd（满 100% 自动填充）';
COMMENT ON COLUMN fe_partner_portal_enrollment.cert_no IS '证书编号 CERT-{课程 code}-{年}-{雪花 id}（结业颁发）';
COMMENT ON COLUMN fe_partner_portal_enrollment.cert_valid_to IS '证书有效期 yyyy-MM-dd（结业日 +365 天，临期 60 天提醒复训）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_enrollment_partner ON fe_partner_portal_enrollment (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_enrollment_course ON fe_partner_portal_enrollment (del_flag, course_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_enrollment_status ON fe_partner_portal_enrollment (del_flag, status);
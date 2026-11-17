-- =============================================================================
-- 伙伴关系管理系统 · 05 卷 Batch E6 · 变更管理 change（20261116-chenweihua）
-- 契约：05-机会服务与治理域.md §5.9；附录 A.100.21（ChangeRequest）；demo change.ts changeSeed
-- 表：fe_partner_change_request（变更申请，无 version 列——附录 A.100.21 未列 version）
-- 裁决：
--   1) 各日期 date 粒度（submittedAt/approvedAt/implementedAt/effectiveDate），实体 String yyyy-MM-dd。
--   2) fieldName/oldValue/newValue/approver/opinion/approvedAt/implementedAt/effectiveDate/implementNote 可空。
--   3) submit 缺省 status=pending、changeNo="CR-"+year+"-"+雪花、submittedAt=today；
--      review 置 approved/rejected+approver/opinion/approvedAt；implement 置 implemented+effectiveDate/implementNote/implementedAt。
--      operator 只校验不落库（ChangeRequest 无 operator 字段）；updateById 不做乐观锁。
--   4) 种子 18 条 cr01–cr18 → id 9241–9258；partnerId p0NN→90NN（迁移 49 演示伙伴）；逐字搬 demo。
--   5) 默认排序 submittedAt DESC → id ASC（DB 分页）。
-- 幂等：ON CONFLICT (id) DO NOTHING；create_by='system'。
-- =============================================================================

CREATE TABLE IF NOT EXISTS fe_partner_change_request (
    id              bigint        NOT NULL,
    change_no       varchar(64)   NOT NULL,
    partner_id      bigint        NOT NULL,
    type            varchar(20)   NOT NULL,
    category        varchar(40)   NOT NULL,
    title           varchar(200)  NOT NULL,
    field_name      varchar(100),
    old_value       varchar(500),
    new_value       varchar(500),
    reason          varchar(1000) NOT NULL,
    impact          varchar(20)   NOT NULL,
    submitter       varchar(64)   NOT NULL,
    submitted_at    date          NOT NULL,
    status          varchar(20)   NOT NULL,
    approver        varchar(64),
    opinion         varchar(1000),
    approved_at     date,
    implemented_at  date,
    effective_date  date,
    implement_note  varchar(1000),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_change_request PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_partner_change_partner   ON fe_partner_change_request (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_change_status    ON fe_partner_change_request (del_flag, status);
CREATE INDEX IF NOT EXISTS idx_partner_change_type      ON fe_partner_change_request (del_flag, type);
CREATE INDEX IF NOT EXISTS idx_partner_change_submitted ON fe_partner_change_request (submitted_at);

COMMENT ON TABLE  fe_partner_change_request IS '伙伴变更申请（05 卷 §5.9 change）';
COMMENT ON COLUMN fe_partner_change_request.id IS '雪花 id（字符串出参）';
COMMENT ON COLUMN fe_partner_change_request.change_no IS '变更单号 CR-yyyy-雪花';
COMMENT ON COLUMN fe_partner_change_request.partner_id IS '关联伙伴 id';
COMMENT ON COLUMN fe_partner_change_request.type IS '类型 info/ecn';
COMMENT ON COLUMN fe_partner_change_request.category IS '变更分类（info: basic/contact/address/qualification；ecn: process/material/drawing/package）';
COMMENT ON COLUMN fe_partner_change_request.title IS '变更标题';
COMMENT ON COLUMN fe_partner_change_request.field_name IS '变更字段名（可空）';
COMMENT ON COLUMN fe_partner_change_request.old_value IS '原值（可空）';
COMMENT ON COLUMN fe_partner_change_request.new_value IS '新值（可空）';
COMMENT ON COLUMN fe_partner_change_request.reason IS '变更原因';
COMMENT ON COLUMN fe_partner_change_request.impact IS '影响程度 low/medium/high';
COMMENT ON COLUMN fe_partner_change_request.submitter IS '提交人';
COMMENT ON COLUMN fe_partner_change_request.submitted_at IS '提交日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_change_request.status IS '状态 pending/approved/rejected/implemented';
COMMENT ON COLUMN fe_partner_change_request.approver IS '审批人（可空）';
COMMENT ON COLUMN fe_partner_change_request.opinion IS '审批意见（可空）';
COMMENT ON COLUMN fe_partner_change_request.approved_at IS '审批日期（可空）';
COMMENT ON COLUMN fe_partner_change_request.implemented_at IS '实施日期（可空）';
COMMENT ON COLUMN fe_partner_change_request.effective_date IS '生效日期（可空）';
COMMENT ON COLUMN fe_partner_change_request.implement_note IS '实施说明（可空）';
COMMENT ON COLUMN fe_partner_change_request.remark IS '备注';
COMMENT ON COLUMN fe_partner_change_request.del_flag IS '逻辑删 0 存在 1 删除';
COMMENT ON COLUMN fe_partner_change_request.tenant_id IS '租户 id';
COMMENT ON COLUMN fe_partner_change_request.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_change_request.create_time IS '创建时间';
COMMENT ON COLUMN fe_partner_change_request.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_change_request.update_time IS '更新时间';

-- 变更申请种子（18 条，逐字搬 demo change.ts changeSeed）
INSERT INTO fe_partner_change_request
    (id, change_no, partner_id, type, category, title, field_name, old_value, new_value, reason, impact,
     submitter, submitted_at, status, approver, opinion, approved_at, implemented_at, effective_date, implement_note,
     del_flag, tenant_id, create_by, create_time)
VALUES
    (9241, 'CR-2026-0001', 9001, 'info', 'basic', '工商注册名称变更', '企业名称', '华鼎精密机械有限公司', '华鼎精密科技集团有限公司', '伙伴完成集团化重组，营业执照已变更', 'high', '采购部·周敏', '2026-11-12', 'pending', NULL, NULL, NULL, NULL, NULL, NULL, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9242, 'CR-2026-0002', 9003, 'ecn', 'process', '精密轴承热处理工艺变更', '热处理工艺', '盐浴淬火', '真空淬火', '提升硬度一致性，降低变形率', 'high', '采购部·周敏', '2026-11-13', 'pending', NULL, NULL, NULL, NULL, NULL, NULL, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9243, 'CR-2026-0003', 9007, 'info', 'contact', '主联系人变更', '主联系人', '王建国', '李晓明', '原联系人离职，交接已完成', 'low', '渠道部·孙涛', '2026-11-14', 'pending', NULL, NULL, NULL, NULL, NULL, NULL, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9244, 'CR-2026-0004', 9013, 'ecn', 'material', '密封圈材质替代', '密封圈材质', 'NBR 丁腈橡胶', 'FKM 氟橡胶', '高温工况需求，耐温等级提升', 'medium', '采购部·林川', '2026-11-10', 'pending', NULL, NULL, NULL, NULL, NULL, NULL, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9245, 'CR-2026-0005', 9011, 'info', 'qualification', 'ISO9001 证书更新', 'ISO9001 证书号', 'ISO-2023-0111', 'ISO-2026-0111', '证书到期换证，新证已下发', 'medium', '采购部·林川', '2026-11-11', 'pending', NULL, NULL, NULL, NULL, NULL, NULL, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9246, 'CR-2026-0006', 9015, 'ecn', 'drawing', '控制器图纸版本升级', '图纸版本', 'Rev A', 'Rev B', '优化散热结构，消除干涉', 'medium', '数字部·郑楠', '2026-11-05', 'approved', '技术总监·何静', '同意，实施后请同步版本并归档旧图', '2026-11-06', NULL, NULL, NULL, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9247, 'CR-2026-0007', 9018, 'info', 'address', '注册地址变更', '注册地址', '高新区科创路 12 号', '高新区科创路 88 号', '园区整体搬迁', 'low', '工程部·赵宇', '2026-11-08', 'approved', '行政部·钱进', '同意，请同步更新营业执照副本', '2026-11-09', NULL, NULL, NULL, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9248, 'CR-2026-0008', 9019, 'ecn', 'package', '出口包装规格变更', '包装规格', '普通纸箱', '免熏蒸胶合板箱', '出口目的国检疫要求', 'medium', '采购部·林川', '2026-11-07', 'approved', '采购总监·何静', '同意，注意出口木质包装检疫证书', '2026-11-08', NULL, NULL, NULL, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9249, 'CR-2026-0009', 9002, 'info', 'basic', '法定代表人变更', '法定代表人', '张伟业', '张承业', '董事会换届', 'high', '采购部·周敏', '2026-10-20', 'implemented', '采购总监·何静', '同意，营业执照已核验', '2026-10-21', '2026-10-22', '2026-10-22', '营业执照与银行预留信息已同步', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9250, 'CR-2026-0010', 9001, 'ecn', 'process', '新增自动化装配线', '装配工艺', '人工装配', '半自动装配线', '提升产能与一致性', 'medium', '采购部·周敏', '2026-10-15', 'implemented', '技术总监·何静', '同意，首件检验合格后切换', '2026-10-16', '2026-10-18', '2026-10-18', '首件检验合格，已切换量产', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9251, 'CR-2026-0011', 9024, 'info', 'contact', '对账联系人变更', '对账联系人', '赵会计', '钱会计', '财务岗位轮换', 'low', '渠道部·吴迪', '2026-10-25', 'implemented', '渠道部·孙涛', '同意', '2026-10-26', '2026-10-26', '2026-10-26', '联系人已更新并通知财务', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9252, 'CR-2026-0012', 9003, 'ecn', 'material', '润滑油供应商变更', '润滑油供应商', '甲方供应', '乙方认证供应', '降本与供货稳定性', 'high', '采购部·周敏', '2026-10-10', 'implemented', '采购总监·何静', '同意，须小批量试用合格', '2026-10-11', '2026-10-20', '2026-10-20', '试用合格，已切换批量供货', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9253, 'CR-2026-0013', 9007, 'info', 'qualification', '营业执照更新', '营业执照有效期', '2026-11-30', '2031-11-30', '执照到期续期', 'low', '渠道部·孙涛', '2026-11-01', 'implemented', '渠道部·吴迪', '同意', '2026-11-02', '2026-11-02', '2026-11-02', '新执照副本已归档', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9254, 'CR-2026-0014', 9012, 'ecn', 'drawing', '电池组结构图纸变更', '图纸版本', 'Rev A', 'Rev B', '加强壳体防护等级', 'medium', '采购部·林川', '2026-10-28', 'implemented', '技术总监·何静', '同意', '2026-10-29', '2026-11-01', '2026-11-01', '图纸 Rev B 已下发产线', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9255, 'CR-2026-0015', 9021, 'info', 'basic', '企业名称变更', '企业名称', '中原失信贸易商行', '中原诚信贸易有限公司', '试图以更名规避失信记录', 'high', '渠道部·吴迪', '2026-11-03', 'rejected', '渠道部·孙涛', '驳回，伙伴已列入黑名单，不受理任何变更', '2026-11-04', NULL, NULL, NULL, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9256, 'CR-2026-0016', 9010, 'ecn', 'material', '关键原材料替代', '原材料牌号', '牌号 A', '牌号 B', '降低成本', 'high', '渠道部·吴迪', '2026-11-06', 'rejected', '采购总监·何静', '驳回，伙伴处于冻结状态，请先解冻再申请', '2026-11-07', NULL, NULL, NULL, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9257, 'CR-2026-0017', 9005, 'info', 'address', '办公地址变更', '办公地址', '软件园 A 座', '软件园 C 座', '扩租搬迁', 'low', '数字部·郑楠', '2026-11-09', 'rejected', '行政部·钱进', '驳回，请补充新址产权证明后再报', '2026-11-10', NULL, NULL, NULL, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9258, 'CR-2026-0018', 9014, 'ecn', 'package', '食品级包材变更', '包材材质', '普通 PE', '食品级 PE', '食品接触合规升级', 'medium', '采购部·林川', '2026-11-12', 'rejected', '质量部·何琳', '驳回，缺少食品接触材料合规检测报告', '2026-11-13', NULL, NULL, NULL, '0', '000000', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;
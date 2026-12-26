package org.flowengine.audit.application.ai;

import org.flowengine.audit.application.dto.ActionVerifyCmd;
import org.flowengine.audit.application.dto.DashboardOverview;
import org.flowengine.audit.application.dto.DeficiencyDetail;
import org.flowengine.audit.application.dto.NameValue;
import org.flowengine.audit.application.dto.RiskAssessCmd;
import org.flowengine.audit.application.dto.RiskDetail;
import org.flowengine.audit.application.dto.RiskStatusCmd;
import org.flowengine.audit.application.service.AuditDashboardAppService;
import org.flowengine.audit.application.service.ControlAppService;
import org.flowengine.audit.application.service.ControlTestAppService;
import org.flowengine.audit.application.service.CsaAppService;
import org.flowengine.audit.application.service.DeficiencyAppService;
import org.flowengine.audit.application.service.RcmAppService;
import org.flowengine.audit.application.service.RiskAppService;
import org.flowengine.audit.application.service.SodAppService;
import org.flowengine.audit.domain.model.entity.Control;
import org.flowengine.audit.domain.model.entity.ControlTest;
import org.flowengine.audit.domain.model.entity.CsaTask;
import org.flowengine.audit.domain.model.entity.Deficiency;
import org.flowengine.audit.domain.model.entity.DeficiencyAction;
import org.flowengine.audit.domain.model.entity.Rcm;
import org.flowengine.audit.domain.model.entity.Risk;
import org.flowengine.audit.domain.model.entity.RiskAssessment;
import org.flowengine.audit.domain.model.entity.SodConflict;
import org.flowengine.audit.domain.model.query.ControlQuery;
import org.flowengine.audit.domain.model.query.ControlTestQuery;
import org.flowengine.audit.domain.model.query.CsaTaskQuery;
import org.flowengine.audit.domain.model.query.DeficiencyQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.RcmQuery;
import org.flowengine.audit.domain.model.query.RiskQuery;
import org.flowengine.audit.domain.model.query.SodConflictQuery;
import org.flowengine.audit.domain.model.stat.HeatmapCell;
import org.flowengine.audit.domain.model.stat.RcmCoverage;
import org.flowengine.audit.domain.model.stat.RiskBrief;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import static org.flowengine.audit.application.ai.AuditAiSupport.actor;
import static org.flowengine.audit.application.ai.AuditAiSupport.fmt;
import static org.flowengine.audit.application.ai.AuditAiSupport.map;
import static org.flowengine.audit.application.ai.AuditAiSupport.opt;
import static org.flowengine.audit.application.ai.AuditAiSupport.optInt;
import static org.flowengine.audit.application.ai.AuditAiSupport.page;
import static org.flowengine.audit.application.ai.AuditAiSupport.pageNum;
import static org.flowengine.audit.application.ai.AuditAiSupport.pageSize;
import static org.flowengine.audit.application.ai.AuditAiSupport.req;
import static org.flowengine.audit.application.ai.AuditAiSupport.requiredInt;
import static org.flowengine.audit.application.ai.AuditAiSupport.requirePermission;
import static org.flowengine.audit.application.ai.AuditAiSupport.schema;
import static org.flowengine.audit.application.ai.AuditAiSupport.str;

/**
 * 内控审计 AI 能力（P0）：10 个只读工具 + 4 个写工具。
 *
 * <p>只读工具直接复用审计应用服务的分页/详情/统计查询，与后台页面同源同口径；
 * 写工具标记为 {@code WRITE}，由 workai 能力执行器自动生成审批单，
 * 审批通过后以申请人身份执行一次并写入 {@code audit_operation_log} 与 AI 运行审计。
 * 编码、描述与参数 Schema 以本类为准；数据库 {@code fe_ai_capability} 只存启停与审批策略。
 */
@Configuration
public class AuditCopilotCapabilities {

    private static final String CATEGORY = "内控审计";
    private static final int MAX_PAGE_SIZE = 20;

    AuditCopilotCapabilities(org.springframework.beans.factory.ObjectProvider<AuditAiIdentityResolver> identityResolver) {
        AuditAiSupport.bindIdentityResolver(identityResolver.getIfAvailable());
    }

    // ===================== 只读工具（10） =====================

    @Bean
    public WaCapabilityHandler auditDashboardOverview(AuditDashboardAppService svc) {
        return new AuditCapability("audit.dashboard.overview", "内控审计驾驶舱总览",
                "查询内控审计驾驶舱核心指标：风险总数/关键风险/重大及高风险数量/风险等级与维度分布、控制总数/关键控制/测试覆盖率与有效率、"
                        + "RCM 发布情况与最新已发布矩阵覆盖率，以及高风险 Top 清单。回答内控整体状况、上报摘要前优先调用。",
                "READ", schema(), (ctx, args) -> {
            requirePermission(ctx, "audit:dashboard:query");
            DashboardOverview o = svc.overview();
            List<Map<String, Object>> topRisks = new ArrayList<>();
            if (o.getTopRisks() != null) {
                for (Risk r : o.getTopRisks()) {
                    if (topRisks.size() >= 5) {
                        break;
                    }
                    topRisks.add(riskBrief(r));
                }
            }
            return map(
                    "risk", map(
                            "total", o.getRiskTotal(),
                            "keyTotal", o.getKeyRiskTotal(),
                            "critical", o.getCriticalRiskCount(),
                            "high", o.getHighRiskCount(),
                            "active", o.getActiveRiskCount(),
                            "draft", o.getDraftRiskCount(),
                            "assessCount", o.getAssessCount(),
                            "levelDist", nameValues(o.getRiskLevelDist()),
                            "dimensionDist", nameValues(o.getDimensionDist()),
                            "statusDist", nameValues(o.getRiskStatusDist())),
                    "control", map(
                            "total", o.getControlTotal(),
                            "keyTotal", o.getKeyControlTotal(),
                            "tested", o.getControlTested(),
                            "effective", o.getControlEffective(),
                            "testRate", o.getControlTestRate(),
                            "effectiveRate", o.getControlEffectiveRate(),
                            "modeDist", nameValues(o.getControlModeDist()),
                            "effectivenessDist", nameValues(o.getControlEffectivenessDist())),
                    "rcm", map(
                            "total", o.getRcmTotal(),
                            "published", o.getPublishedRcmCount(),
                            "latestId", o.getLatestRcmId(),
                            "latestName", o.getLatestRcmName(),
                            "latestYear", o.getLatestRcmYear(),
                            "latestVersion", o.getLatestRcmVersion(),
                            "coverageRate", o.getCoverageRate(),
                            "keyCoverageRate", o.getKeyCoverageRate(),
                            "statusDist", nameValues(o.getRcmStatusDist())),
                    "topRisks", topRisks);
        });
    }

    @Bean
    public WaCapabilityHandler auditRiskQuery(RiskAppService svc) {
        return new AuditCapability("audit.risk.query", "查询风险库",
                "按关键词、风险等级、状态、风险维度、是否关键风险、责任人或分类分页查询风险库，返回总数与风险摘要列表。",
                "READ", schema(
                        opt("keyword", "string", "风险名称/编码模糊关键词"),
                        opt("riskLevel", "string", "风险等级：CRITICAL/HIGH/MEDIUM/LOW"),
                        opt("status", "string", "状态：DRAFT/ASSESSED/ACTIVE/CLOSED/CANCELLED"),
                        opt("dimension", "string", "风险维度：STRATEGY/MARKET/OPERATION/FINANCE/LEGAL/COMPLIANCE 等"),
                        opt("isKey", "integer", "是否关键风险：1 是，0 否"),
                        opt("ownerName", "string", "责任人姓名"),
                        opt("categoryId", "string", "风险分类 ID（含下级分类）"),
                        opt("pageNum", "integer", "页码，默认 1"),
                        opt("pageSize", "integer", "每页条数，默认 10，最大 20")),
                (ctx, args) -> {
                    requirePermission(ctx, "audit:risk:query");
                    RiskQuery q = new RiskQuery();
                    q.setKeyword(str(args, "keyword", false, 80));
                    q.setRiskLevel(str(args, "riskLevel", false, 32));
                    q.setStatus(str(args, "status", false, 32));
                    q.setDimension(str(args, "dimension", false, 32));
                    q.setIsKey(optInt(args, "isKey"));
                    q.setOwnerName(str(args, "ownerName", false, 40));
                    q.setCategoryId(str(args, "categoryId", false, 64));
                    q.setPageNum(pageNum(args));
                    q.setPageSize(pageSize(args, 10, MAX_PAGE_SIZE));
                    PageData<Risk> p = svc.page(q);
                    List<Map<String, Object>> rows = new ArrayList<>();
                    for (Risk r : p.getRows()) {
                        rows.add(riskBrief(r));
                    }
                    return page("risks", p.getTotal(), p.getPageNum(), p.getPageSize(), rows);
                });
    }

    @Bean
    public WaCapabilityHandler auditRiskDetail(RiskAppService svc) {
        return new AuditCapability("audit.risk.detail", "查询风险详情",
                "按风险 ID 或风险编码查询单个风险详情与最近评估记录，包含固有/剩余风险评分、等级、策略、责任人、复查时间。",
                "READ", schema(
                        opt("id", "string", "风险 ID"),
                        opt("code", "string", "风险编码（如 R-001），与 id 二选一")),
                (ctx, args) -> {
                    requirePermission(ctx, "audit:risk:query");
                    String id = resolveRiskId(svc, args);
                    RiskDetail detail = svc.detail(id);
                    List<Map<String, Object>> assessments = new ArrayList<>();
                    if (detail.assessments() != null) {
                        for (RiskAssessment a : detail.assessments()) {
                            if (assessments.size() >= 5) {
                                break;
                            }
                            assessments.add(map(
                                    "id", a.getId(),
                                    "assessPeriod", a.getAssessPeriod(),
                                    "assessorName", a.getAssessorName(),
                                    "likelihood", a.getLikelihood(),
                                    "impact", a.getImpact(),
                                    "inherentScore", a.getInherentScore(),
                                    "residualLikelihood", a.getResidualLikelihood(),
                                    "residualImpact", a.getResidualImpact(),
                                    "residualScore", a.getResidualScore(),
                                    "riskLevel", a.getRiskLevel(),
                                    "conclusion", a.getConclusion(),
                                    "suggestion", a.getSuggestion(),
                                    "assessedAt", fmt(a.getAssessedAt())));
                        }
                    }
                    return map("risk", riskBrief(detail.risk()), "recentAssessments", assessments);
                });
    }

    @Bean
    public WaCapabilityHandler auditRiskHeatmap(RiskAppService svc) {
        return new AuditCapability("audit.risk.heatmap", "查询风险热力图",
                "查询风险热力图分布（可能性 1~5 × 影响 1~5 的单元格风险数量），用于识别风险集中区域。",
                "READ", schema(), (ctx, args) -> {
            requirePermission(ctx, "audit:risk:query");
            List<Map<String, Object>> cells = new ArrayList<>();
            for (HeatmapCell c : svc.heatmap()) {
                cells.add(map("likelihood", c.getLikelihood(), "impact", c.getImpact(), "count", c.getCnt()));
            }
            return map("cellCount", cells.size(), "cells", cells);
        });
    }

    @Bean
    public WaCapabilityHandler auditControlQuery(ControlAppService svc) {
        return new AuditCapability("audit.control.query", "查询控制库",
                "按关键词、控制类型、控制方式、执行频率、状态、是否关键控制、责任人分页查询控制措施。",
                "READ", schema(
                        opt("keyword", "string", "控制名称/编码模糊关键词"),
                        opt("controlType", "string", "控制类型，如 PREVENTIVE/DETECTIVE/CORRECTIVE"),
                        opt("controlMode", "string", "控制方式：MANUAL/AUTO/HYBRID"),
                        opt("frequency", "string", "执行频率，如 DAILY/MONTHLY/QUARTERLY/YEARLY/PER_EVENT"),
                        opt("status", "string", "状态"),
                        opt("isKey", "integer", "是否关键控制：1 是，0 否"),
                        opt("ownerName", "string", "责任人姓名"),
                        opt("pageNum", "integer", "页码，默认 1"),
                        opt("pageSize", "integer", "每页条数，默认 10，最大 20")),
                (ctx, args) -> {
                    requirePermission(ctx, "audit:control:query");
                    ControlQuery q = new ControlQuery();
                    q.setKeyword(str(args, "keyword", false, 80));
                    q.setControlType(str(args, "controlType", false, 32));
                    q.setControlMode(str(args, "controlMode", false, 32));
                    q.setFrequency(str(args, "frequency", false, 32));
                    q.setStatus(str(args, "status", false, 32));
                    q.setIsKey(optInt(args, "isKey"));
                    q.setOwnerName(str(args, "ownerName", false, 40));
                    q.setPageNum(pageNum(args));
                    q.setPageSize(pageSize(args, 10, MAX_PAGE_SIZE));
                    PageData<Control> p = svc.page(q);
                    List<Map<String, Object>> rows = new ArrayList<>();
                    for (Control c : p.getRows()) {
                        rows.add(map(
                                "id", c.getId(),
                                "code", c.getCode(),
                                "name", c.getName(),
                                "objective", c.getObjective(),
                                "controlType", c.getControlType(),
                                "controlMode", c.getControlMode(),
                                "frequency", c.getFrequency(),
                                "isKey", c.getIsKey(),
                                "ownerName", c.getOwnerName(),
                                "designEffectiveness", c.getDesignEffectiveness(),
                                "operatingEffectiveness", c.getOperatingEffectiveness(),
                                "status", c.getStatus(),
                                "nextTestAt", fmt(c.getNextTestAt())));
                    }
                    return page("controls", p.getTotal(), p.getPageNum(), p.getPageSize(), rows);
                });
    }

    @Bean
    public WaCapabilityHandler auditRcmCoverage(RcmAppService svc) {
        return new AuditCapability("audit.rcm.coverage", "查询 RCM 控制矩阵覆盖率",
                "查询指定 RCM 控制矩阵对风险的覆盖情况（总体覆盖率、关键风险覆盖率、条目数、未覆盖风险清单）；不传 rcmId 时自动取最新已发布矩阵。",
                "READ", schema(
                        opt("rcmId", "string", "RCM 控制矩阵 ID；为空时取最新已发布矩阵")),
                (ctx, args) -> {
                    requirePermission(ctx, "audit:rcm:query");
                    String rcmId = str(args, "rcmId", false, 64);
                    String source = "指定矩阵";
                    if (rcmId.isEmpty()) {
                        RcmQuery q = new RcmQuery();
                        q.setStatus("PUBLISHED");
                        q.setPageNum(1);
                        q.setPageSize(5);
                        PageData<Rcm> p = svc.page(q);
                        if (p.getRows().isEmpty()) {
                            throw new IllegalArgumentException("当前没有已发布的 RCM 控制矩阵");
                        }
                        rcmId = p.getRows().get(0).getId();
                        source = "最新已发布矩阵";
                    }
                    RcmCoverage cov = svc.coverage(rcmId);
                    List<Map<String, Object>> uncovered = new ArrayList<>();
                    if (cov.getUncovered() != null) {
                        for (RiskBrief r : cov.getUncovered()) {
                            if (uncovered.size() >= 10) {
                                break;
                            }
                            uncovered.add(map("id", r.getId(), "code", r.getCode(), "name", r.getName(),
                                    "riskLevel", r.getRiskLevel(), "isKey", r.getIsKey()));
                        }
                    }
                    return map(
                            "source", source,
                            "rcmId", cov.getRcmId(),
                            "totalRisks", cov.getTotalRisks(),
                            "coveredRisks", cov.getCoveredRisks(),
                            "keyRisks", cov.getKeyRisks(),
                            "keyCovered", cov.getKeyCovered(),
                            "coverageRate", cov.getCoverageRate(),
                            "keyCoverageRate", cov.getKeyCoverageRate(),
                            "itemCount", cov.getItemCount(),
                            "duplicatedRisks", cov.getDuplicatedRisks(),
                            "uncoveredCount", cov.getUncovered() == null ? 0 : cov.getUncovered().size(),
                            "uncovered", uncovered);
                });
    }

    @Bean
    public WaCapabilityHandler auditTestQuery(ControlTestAppService svc) {
        return new AuditCapability("audit.test.query", "查询控制测试",
                "按关键词、控制 ID、测试类型、测试结论、测试状态、是否关键控制分页查询控制测试计划与执行结果。",
                "READ", schema(
                        opt("keyword", "string", "测试名称/编号/控制名称关键词"),
                        opt("controlId", "string", "控制 ID"),
                        opt("testType", "string", "测试类型，如 DESIGN/OPERATING"),
                        opt("conclusion", "string", "测试结论，如 EFFECTIVE/PARTIAL/INEFFECTIVE"),
                        opt("status", "string", "测试状态"),
                        opt("isKeyControl", "integer", "是否关键控制：1 是，0 否"),
                        opt("pageNum", "integer", "页码，默认 1"),
                        opt("pageSize", "integer", "每页条数，默认 10，最大 20")),
                (ctx, args) -> {
                    requirePermission(ctx, "audit:test:query");
                    ControlTestQuery q = new ControlTestQuery();
                    q.setKeyword(str(args, "keyword", false, 80));
                    q.setControlId(str(args, "controlId", false, 64));
                    q.setTestType(str(args, "testType", false, 32));
                    q.setConclusion(str(args, "conclusion", false, 32));
                    q.setStatus(str(args, "status", false, 32));
                    q.setIsKeyControl(optInt(args, "isKeyControl"));
                    q.setPageNum(pageNum(args));
                    q.setPageSize(pageSize(args, 10, MAX_PAGE_SIZE));
                    PageData<ControlTest> p = svc.pagePlan(q);
                    List<Map<String, Object>> rows = new ArrayList<>();
                    for (ControlTest t : p.getRows()) {
                        rows.add(map(
                                "id", t.getId(),
                                "code", t.getCode(),
                                "controlId", t.getControlId(),
                                "controlCode", t.getControlCode(),
                                "controlName", t.getControlName(),
                                "testType", t.getTestType(),
                                "periodStart", fmt(t.getPeriodStart()),
                                "periodEnd", fmt(t.getPeriodEnd()),
                                "sampleSize", t.getSampleSize(),
                                "deviationCount", t.getDeviationCount(),
                                "conclusion", t.getConclusion(),
                                "isKeyControl", t.getIsKeyControl(),
                                "deficiencyCandidate", t.getDeficiencyCandidate(),
                                "deficiencyId", t.getDeficiencyId(),
                                "testerName", t.getTesterName(),
                                "status", t.getStatus(),
                                "nextTestAt", fmt(t.getNextTestAt())));
                    }
                    return page("tests", p.getTotal(), p.getPageNum(), p.getPageSize(), rows);
                });
    }

    @Bean
    public WaCapabilityHandler auditCsaQuery(CsaAppService svc) {
        return new AuditCapability("audit.csa.query", "查询 CSA 自评任务",
                "按方案 ID、任务状态、填报组织、关键词分页查询 CSA（控制自我评估）任务及得分、答题进度。",
                "READ", schema(
                        opt("schemeId", "string", "CSA 评估方案 ID"),
                        opt("status", "string", "任务状态，如 PENDING/DRAFT/SUBMITTED/REVIEWED"),
                        opt("respondentOrgName", "string", "填报组织名称关键词"),
                        opt("keyword", "string", "任务编号/流程/控制名称关键词"),
                        opt("pageNum", "integer", "页码，默认 1"),
                        opt("pageSize", "integer", "每页条数，默认 10，最大 20")),
                (ctx, args) -> {
                    requirePermission(ctx, "audit:csa:query");
                    CsaTaskQuery q = new CsaTaskQuery();
                    q.setSchemeId(str(args, "schemeId", false, 64));
                    q.setStatus(str(args, "status", false, 32));
                    q.setRespondentOrgName(str(args, "respondentOrgName", false, 80));
                    q.setKeyword(str(args, "keyword", false, 80));
                    q.setPageNum(pageNum(args));
                    q.setPageSize(pageSize(args, 10, MAX_PAGE_SIZE));
                    PageData<CsaTask> p = svc.pageTask(q);
                    List<Map<String, Object>> rows = new ArrayList<>();
                    for (CsaTask t : p.getRows()) {
                        rows.add(map(
                                "id", t.getId(),
                                "taskNo", t.getTaskNo(),
                                "schemeId", t.getSchemeId(),
                                "schemeCode", t.getSchemeCode(),
                                "respondentOrgName", t.getRespondentOrgName(),
                                "processName", t.getProcessName(),
                                "controlId", t.getControlId(),
                                "controlName", t.getControlName(),
                                "respondentName", t.getRespondentName(),
                                "status", t.getStatus(),
                                "totalScore", t.getTotalScore(),
                                "questionCount", t.getQuestionCount(),
                                "answeredCount", t.getAnsweredCount(),
                                "submittedAt", fmt(t.getSubmittedAt()),
                                "reviewedAt", fmt(t.getReviewedAt())));
                    }
                    return page("tasks", p.getTotal(), p.getPageNum(), p.getPageSize(), rows);
                });
    }

    @Bean
    public WaCapabilityHandler auditDeficiencyQuery(DeficiencyAppService svc) {
        return new AuditCapability("audit.deficiency.query", "查询缺陷清单",
                "按关键词、缺陷等级、来源、状态、责任人、是否超期分页查询内控缺陷，返回等级、定级分、整改期限、超期与升级标识。",
                "READ", schema(
                        opt("keyword", "string", "缺陷标题/编码关键词"),
                        opt("level", "string", "缺陷等级：MAJOR/IMPORTANT/GENERAL"),
                        opt("source", "string", "缺陷来源：TEST/CSA/EXTERNAL/MANUAL"),
                        opt("status", "string", "缺陷状态：DRAFT/CERTIFIED/RECTIFYING/CLOSED/ESCALATED"),
                        opt("ownerName", "string", "整改责任人姓名"),
                        opt("overdue", "integer", "是否超期：1 是，0 否"),
                        opt("pageNum", "integer", "页码，默认 1"),
                        opt("pageSize", "integer", "每页条数，默认 10，最大 20")),
                (ctx, args) -> {
                    requirePermission(ctx, "audit:deficiency:query");
                    DeficiencyQuery q = new DeficiencyQuery();
                    q.setKeyword(str(args, "keyword", false, 80));
                    q.setLevel(str(args, "level", false, 32));
                    q.setSource(str(args, "source", false, 32));
                    q.setStatus(str(args, "status", false, 32));
                    q.setOwnerName(str(args, "ownerName", false, 40));
                    q.setOverdue(optInt(args, "overdue"));
                    q.setPageNum(pageNum(args));
                    q.setPageSize(pageSize(args, 10, MAX_PAGE_SIZE));
                    PageData<Deficiency> p = svc.page(q);
                    List<Map<String, Object>> rows = new ArrayList<>();
                    for (Deficiency d : p.getRows()) {
                        rows.add(deficiencyBrief(d));
                    }
                    return page("deficiencies", p.getTotal(), p.getPageNum(), p.getPageSize(), rows);
                });
    }

    @Bean
    public WaCapabilityHandler auditSodConflictQuery(SodAppService svc) {
        return new AuditCapability("audit.sod.conflict.query", "查询不相容职责（SoD）冲突",
                "按关键词、处理状态、风险等级、规则 ID 分页查询不相容职责冲突清单及其处理/豁免状态。",
                "READ", schema(
                        opt("keyword", "string", "规则/人员/角色关键词"),
                        opt("status", "string", "冲突状态，如 OPEN/HANDLING/WAIVED/HANDLED"),
                        opt("riskLevel", "string", "风险等级：HIGH/MEDIUM/LOW"),
                        opt("ruleId", "string", "SoD 规则 ID"),
                        opt("pageNum", "integer", "页码，默认 1"),
                        opt("pageSize", "integer", "每页条数，默认 10，最大 20")),
                (ctx, args) -> {
                    requirePermission(ctx, "audit:sod:query");
                    SodConflictQuery q = new SodConflictQuery();
                    q.setKeyword(str(args, "keyword", false, 80));
                    q.setStatus(str(args, "status", false, 32));
                    q.setRiskLevel(str(args, "riskLevel", false, 32));
                    q.setRuleId(str(args, "ruleId", false, 64));
                    q.setPageNum(pageNum(args));
                    q.setPageSize(pageSize(args, 10, MAX_PAGE_SIZE));
                    PageData<SodConflict> p = svc.conflictPage(q);
                    List<Map<String, Object>> rows = new ArrayList<>();
                    for (SodConflict c : p.getRows()) {
                        rows.add(map(
                                "id", c.getId(),
                                "ruleId", c.getRuleId(),
                                "ruleCode", c.getRuleCode(),
                                "ruleName", c.getRuleName(),
                                "userName", c.getUserName(),
                                "roleA", c.getRoleA(),
                                "roleB", c.getRoleB(),
                                "conflictDesc", c.getConflictDesc(),
                                "riskLevel", c.getRiskLevel(),
                                "status", c.getStatus(),
                                "handleMeasure", c.getHandleMeasure(),
                                "handler", c.getHandler(),
                                "handledAt", fmt(c.getHandledAt()),
                                "waiveReason", c.getWaiveReason(),
                                "waiveDeadline", fmt(c.getWaiveDeadline())));
                    }
                    return page("conflicts", p.getTotal(), p.getPageNum(), p.getPageSize(), rows);
                });
    }

    // ===================== 写工具（4，均走审批） =====================

    @Bean
    public WaCapabilityHandler auditRiskAssess(RiskAppService svc) {
        return new AuditCapability("audit.risk.assess", "风险评估打分",
                "对指定风险进行年度/专项评估：按 1~5 分填写固有与剩余可能性/影响，自动计算分值、风险等级并生成评估记录与操作留痕。"
                        + "该操作会产生写操作，需审批通过后执行。",
                "WRITE", schema(
                        opt("id", "string", "风险 ID，与 code 二选一"),
                        opt("code", "string", "风险编码，与 id 二选一"),
                        req("likelihood", "integer", "固有可能性 1~5"),
                        req("impact", "integer", "固有影响 1~5"),
                        req("residualLikelihood", "integer", "剩余可能性 1~5"),
                        req("residualImpact", "integer", "剩余影响 1~5"),
                        opt("assessPeriod", "string", "评估期间，如 2026年度；为空默认取当前年月"),
                        opt("conclusion", "string", "评估结论"),
                        opt("suggestion", "string", "管控建议")),
                (ctx, args) -> {
                    requirePermission(ctx, "audit:risk:assess");
                    String id = resolveRiskId(svc, args);
                    RiskAssessCmd cmd = new RiskAssessCmd(
                            str(args, "assessPeriod", false, 32),
                            requiredInt(args, "likelihood", 1, 5),
                            requiredInt(args, "impact", 1, 5),
                            requiredInt(args, "residualLikelihood", 1, 5),
                            requiredInt(args, "residualImpact", 1, 5),
                            str(args, "conclusion", false, 500),
                            str(args, "suggestion", false, 500));
                    RiskAssessment a = svc.assess(id, cmd, actor(ctx));
                    return map(
                            "assessmentId", a.getId(),
                            "riskId", a.getRiskId(),
                            "riskCode", a.getRiskCode(),
                            "riskName", a.getRiskName(),
                            "assessPeriod", a.getAssessPeriod(),
                            "inherentScore", a.getInherentScore(),
                            "residualScore", a.getResidualScore(),
                            "riskLevel", a.getRiskLevel(),
                            "assessor", a.getAssessor(),
                            "assessedAt", fmt(a.getAssessedAt()));
                });
    }

    @Bean
    public WaCapabilityHandler auditRiskStatusChange(RiskAppService svc) {
        return new AuditCapability("audit.risk.status.change", "变更风险状态",
                "按风险状态机流转风险状态（DRAFT→ASSESSED/CANCELLED、ASSESSED→ACTIVE/DRAFT/CANCELLED、ACTIVE→CLOSED，终态不可回退）；未完成评估的风险不可进入 ACTIVE 状态。"
                        + "该操作会产生写操作，需审批通过后执行。",
                "WRITE", schema(
                        opt("id", "string", "风险 ID，与 code 二选一"),
                        opt("code", "string", "风险编码，与 id 二选一"),
                        req("status", "string", "目标状态：DRAFT/ASSESSED/ACTIVE/CLOSED/CANCELLED（需符合风险状态机流转）"),
                        opt("reason", "string", "变更原因")),
                (ctx, args) -> {
                    requirePermission(ctx, "audit:risk:edit");
                    String id = resolveRiskId(svc, args);
                    String status = str(args, "status", true, 32);
                    String reason = str(args, "reason", false, 300);
                    svc.changeStatus(id, new RiskStatusCmd(status, reason), actor(ctx));
                    Risk risk = svc.detail(id).risk();
                    return map("riskId", risk.getId(), "code", risk.getCode(), "name", risk.getName(),
                            "status", risk.getStatus(), "reason", reason);
                });
    }

    @Bean
    public WaCapabilityHandler auditDeficiencyActionVerify(DeficiencyAppService svc) {
        return new AuditCapability("audit.deficiency.action.verify", "验证缺陷整改措施",
                "对指定整改措施填写验证结论并标记为已验证（VERIFIED），写入验证人与验证时间及操作留痕。该操作会产生写操作，需审批通过后执行。",
                "WRITE", schema(
                        req("actionId", "string", "整改措施 ID"),
                        req("conclusion", "string", "验证结论"),
                        opt("note", "string", "验证说明")),
                (ctx, args) -> {
                    requirePermission(ctx, "audit:deficiency:edit");
                    String actionId = str(args, "actionId", true, 64);
                    DeficiencyAction action = svc.verifyAction(actionId,
                            new ActionVerifyCmd(str(args, "conclusion", true, 300), str(args, "note", false, 500)),
                            actor(ctx));
                    return map(
                            "actionId", action.getId(),
                            "deficiencyId", action.getDeficiencyId(),
                            "status", action.getStatus(),
                            "verifyConclusion", action.getVerifyConclusion(),
                            "verifyNote", action.getVerifyNote(),
                            "verifiedBy", action.getVerifiedBy(),
                            "verifiedAt", fmt(action.getVerifiedAt()));
                });
    }

    @Bean
    public WaCapabilityHandler auditDeficiencyClose(DeficiencyAppService svc) {
        return new AuditCapability("audit.deficiency.close", "关闭缺陷",
                "关闭已整改完成的缺陷：要求缺陷下所有整改措施均为已完成（DONE）或已验证（VERIFIED），否则拒绝；关闭后写入关闭时间与操作留痕。"
                        + "该操作会产生写操作，需审批通过后执行。",
                "WRITE", schema(
                        opt("id", "string", "缺陷 ID，与 code 二选一"),
                        opt("code", "string", "缺陷编码，与 id 二选一")),
                (ctx, args) -> {
                    requirePermission(ctx, "audit:deficiency:close");
                    String id = resolveDeficiencyId(svc, args);
                    Deficiency d = svc.close(id, actor(ctx));
                    return map("deficiencyId", d.getId(), "code", d.getCode(), "title", d.getTitle(),
                            "status", d.getStatus(), "closedAt", fmt(d.getClosedAt()), "closedBy", d.getUpdatedBy());
                });
    }

    // ===================== 内部辅助 =====================

    private record AuditCapability(String code, String name, String description, String sideEffect,
                                   String parametersSchema,
                                   BiFunction<CapabilityContext, Map<String, Object>, Map<String, Object>> fn)
            implements WaCapabilityHandler {

        @Override
        public String category() {
            return CATEGORY;
        }

        @Override
        public Map<String, Object> execute(CapabilityContext ctx, Map<String, Object> args) {
            return fn.apply(ctx, args == null ? Map.of() : args);
        }
    }

    private static String resolveRiskId(RiskAppService svc, Map<String, Object> args) {
        String id = str(args, "id", false, 64);
        if (!id.isEmpty()) {
            return id;
        }
        String code = str(args, "code", false, 64);
        if (code.isEmpty()) {
            throw new IllegalArgumentException("id 与 code 至少填写一个");
        }
        RiskQuery q = new RiskQuery();
        q.setKeyword(code);
        q.setPageNum(1);
        q.setPageSize(20);
        for (Risk r : svc.page(q).getRows()) {
            if (code.equalsIgnoreCase(r.getCode())) {
                return r.getId();
            }
        }
        throw new IllegalArgumentException("未找到风险编码：" + code);
    }

    private static String resolveDeficiencyId(DeficiencyAppService svc, Map<String, Object> args) {
        String id = str(args, "id", false, 64);
        if (!id.isEmpty()) {
            return id;
        }
        String code = str(args, "code", false, 64);
        if (code.isEmpty()) {
            throw new IllegalArgumentException("id 与 code 至少填写一个");
        }
        DeficiencyQuery q = new DeficiencyQuery();
        q.setKeyword(code);
        q.setPageNum(1);
        q.setPageSize(20);
        for (Deficiency d : svc.page(q).getRows()) {
            if (code.equalsIgnoreCase(d.getCode())) {
                return d.getId();
            }
        }
        throw new IllegalArgumentException("未找到缺陷编码：" + code);
    }

    private static List<Map<String, Object>> nameValues(List<NameValue> list) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (list != null) {
            for (NameValue nv : list) {
                out.add(map("code", nv.code(), "label", nv.label(), "value", nv.value()));
            }
        }
        return out;
    }

    private static Map<String, Object> riskBrief(Risk r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("code", r.getCode());
        m.put("name", r.getName());
        m.put("categoryName", r.getCategoryName());
        m.put("dimension", r.getDimension());
        m.put("riskLevel", r.getRiskLevel());
        m.put("inherentScore", r.getInherentScore());
        m.put("residualScore", r.getResidualScore());
        m.put("strategy", r.getStrategy());
        m.put("status", r.getStatus());
        m.put("isKey", r.getIsKey());
        m.put("ownerName", r.getOwnerName());
        m.put("nextReviewAt", fmt(r.getNextReviewAt()));
        return m;
    }

    private static Map<String, Object> deficiencyBrief(Deficiency d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("code", d.getCode());
        m.put("title", d.getTitle());
        m.put("level", d.getLevel());
        m.put("source", d.getSource());
        m.put("status", d.getStatus());
        m.put("reviewStatus", d.getReviewStatus());
        m.put("gradeScore", d.getGradeScore());
        m.put("ownerName", d.getOwnerName());
        m.put("ownerDept", d.getOwnerDept());
        m.put("deadline", fmt(d.getDeadline()));
        m.put("isOverdue", d.getIsOverdue());
        m.put("isEscalated", d.getIsEscalated());
        m.put("controlName", d.getControlName());
        m.put("riskName", d.getRiskName());
        return m;
    }
}
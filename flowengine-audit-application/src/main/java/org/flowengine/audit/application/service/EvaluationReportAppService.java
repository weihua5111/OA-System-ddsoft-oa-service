package org.flowengine.audit.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.EvaluationCmd;
import org.flowengine.audit.application.dto.EvaluationDetail;
import org.flowengine.audit.application.dto.EvaluationSectionCmd;
import org.flowengine.audit.application.dto.ReviewCmd;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.Deficiency;
import org.flowengine.audit.domain.model.entity.EvaluationReport;
import org.flowengine.audit.domain.model.entity.EvaluationSection;
import org.flowengine.audit.domain.model.enums.DeficiencyLevel;
import org.flowengine.audit.domain.model.enums.EvalConclusion;
import org.flowengine.audit.domain.model.enums.EvalReportStatus;
import org.flowengine.audit.domain.model.query.EvaluationQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.repository.DeficiencyRepository;
import org.flowengine.audit.domain.repository.EvaluationRepository;
import org.flowengine.audit.domain.rule.EvaluationConclusionRule;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 内控评价报告应用服务：汇总缺陷/测试/CSA 数据自动生成章节 → 三级复核 → 签发 → 更正版本。
 * 签发后只读，不可直接修改；更正通过 revise 生成版本 +1 的新报告。
 */
@Service
@RequiredArgsConstructor
public class EvaluationReportAppService {

    private static final String DRAFT = EvalReportStatus.DRAFT.getCode();
    private static final String REVIEWING = EvalReportStatus.REVIEWING.getCode();
    private static final String REVIEWED = EvalReportStatus.REVIEWED.getCode();
    private static final String ISSUED = EvalReportStatus.ISSUED.getCode();

    private final EvaluationRepository evaluationRepository;

    private final DeficiencyRepository deficiencyRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    private final ObjectMapper objectMapper;

    public PageData<EvaluationReport> page(EvaluationQuery query) {
        return evaluationRepository.page(query == null ? new EvaluationQuery() : query);
    }

    public EvaluationDetail detail(String id) {
        EvaluationReport report = requireReport(id);
        return new EvaluationDetail(report, evaluationRepository.listSections(id));
    }

    @Transactional
    public EvaluationReport create(EvaluationCmd cmd, String operator) {
        if (cmd == null || !hasText(cmd.reportName())) {
            throw new ServiceException("AUD-EVL-400 报告名称不能为空", 400);
        }
        if (cmd.evalYear() == null || cmd.evalYear() < 2000 || cmd.evalYear() > 2100) {
            throw new ServiceException("AUD-EVL-400 评价年度必须在 2000~2100 之间", 400);
        }
        LocalDateTime now = LocalDateTime.now();
        EvaluationReport report = new EvaluationReport();
        report.setId(newId());
        report.setOrgId(cmd.orgId());
        report.setOrgName(cmd.orgName());
        report.setReportCode(codeGenerator.nextEvr());
        report.setReportName(cmd.reportName().trim());
        report.setEvalYear(cmd.evalYear());
        report.setPeriod(cmd.period());
        report.setScopeText(cmd.scopeText());
        report.setConclusion(EvalConclusion.NA.getCode());
        report.setConclusionReason("草稿，待汇总数据生成后由 R-EVL-001 判定结论");
        report.setMajorDeficiencyCount(0);
        report.setTotalDeficiencyCount(0);
        report.setControlTestCount(0);
        report.setCsaItemCount(0);
        report.setStatus(DRAFT);
        report.setReviewStage(0);
        report.setVersionNo(1);
        report.setRemark(cmd.remark());
        report.setCreatedBy(operator);
        report.setCreatedAt(now);
        report.setUpdatedBy(operator);
        report.setUpdatedAt(now);
        report.setVersion(1);
        evaluationRepository.insert(report);
        opLogger.log("EVALUATION", "CREATE", report.getId(), report.getReportCode(),
                "新建评价报告草稿：" + report.getReportName(), null, operator);
        return report;
    }

    @Transactional
    public EvaluationReport generate(String id, String operator) {
        EvaluationReport report = requireReport(id);
        if (ISSUED.equals(report.getStatus())) {
            throw new ServiceException("AUD-EVL-409 已签发报告不可重新生成，如需更正请走 revise", 409);
        }
        List<Deficiency> deficiencies = deficiencyRepository.listAllActive();
        long major = deficiencies.stream().filter(d -> DeficiencyLevel.MAJOR.getCode().equals(d.getLevel())).count();
        long important = deficiencies.stream().filter(d -> DeficiencyLevel.IMPORTANT.getCode().equals(d.getLevel())).count();
        long general = deficiencies.stream().filter(d -> DeficiencyLevel.GENERAL.getCode().equals(d.getLevel())).count();
        long testCount = deficiencyRepository.countTestAll();
        long csaCount = deficiencyRepository.countCsaAll();
        EvalConclusion conclusion = EvaluationConclusionRule.conclude((int) major, deficiencies.size());

        report.setMajorDeficiencyCount((int) major);
        report.setTotalDeficiencyCount(deficiencies.size());
        report.setControlTestCount((int) testCount);
        report.setCsaItemCount((int) csaCount);
        report.setConclusion(conclusion.getCode());
        report.setConclusionReason(conclusionReason(conclusion, (int) major));
        report.setSummaryJson(writeJson(Map.of(
                "majorCount", major, "importantCount", important, "generalCount", general,
                "total", deficiencies.size(), "controlTestCount", testCount, "csaItemCount", csaCount)));
        report.setUpdatedBy(operator);
        report.setUpdatedAt(LocalDateTime.now());
        evaluationRepository.update(report);

        regenerateSections(report, deficiencies, major, important, general, testCount, csaCount, conclusion, operator);
        opLogger.log("EVALUATION", "GENERATE", report.getId(), report.getReportCode(),
                "汇总生成报告章节：缺陷 " + deficiencies.size() + " / 测试 " + testCount + " / CSA " + csaCount,
                Map.of("conclusion", conclusion.getCode()), operator);
        return report;
    }

    @Transactional
    public EvaluationSection saveSection(EvaluationSectionCmd cmd, String operator) {
        if (cmd == null || !hasText(cmd.reportId())) {
            throw new ServiceException("AUD-EVL-400 报告 ID 不能为空", 400);
        }
        EvaluationReport report = requireReport(cmd.reportId());
        if (ISSUED.equals(report.getStatus())) {
            throw new ServiceException("AUD-EVL-409 报告已签发，章节只读", 409);
        }
        EvaluationSection section;
        LocalDateTime now = LocalDateTime.now();
        if (hasText(cmd.id())) {
            section = evaluationRepository.findSectionById(cmd.id());
            if (section == null || !report.getId().equals(section.getReportId())) {
                throw new ServiceException("AUD-EVL-404 章节不存在", 404);
            }
        } else {
            section = new EvaluationSection();
            section.setId(newId());
            section.setReportId(report.getId());
            section.setOrgId(report.getOrgId());
            section.setCreatedBy(operator);
            section.setCreatedAt(now);
            section.setVersion(1);
        }
        section.setSectionNo(cmd.sectionNo() == null ? section.getSectionNo() : cmd.sectionNo());
        section.setTitle(cmd.title());
        section.setContent(cmd.content());
        section.setDataBlockJson(cmd.dataBlockJson());
        section.setSort(cmd.sort() == null ? section.getSort() : cmd.sort());
        section.setUpdatedBy(operator);
        section.setUpdatedAt(now);
        if (hasText(cmd.id())) {
            evaluationRepository.updateSection(section);
        } else {
            evaluationRepository.insertSection(section);
        }
        return section;
    }

    @Transactional
    public EvaluationReport review(String id, ReviewCmd cmd, String operator) {
        EvaluationReport report = requireReport(id);
        if (ISSUED.equals(report.getStatus())) {
            throw new ServiceException("AUD-EVL-409 已签发报告不可再复核", 409);
        }
        if (cmd == null || cmd.stage() == null || cmd.stage() < 1 || cmd.stage() > 3) {
            throw new ServiceException("AUD-EVL-400 复核层级仅支持 1/2/3", 400);
        }
        int current = report.getReviewStage() == null ? 0 : report.getReviewStage();
        if (cmd.stage() != current + 1) {
            throw new ServiceException("AUD-EVL-409 复核须按 1→2→3 逐级推进，当前层级 " + current, 409);
        }
        report.setReviewStage(cmd.stage());
        report.setReviewer(operator);
        report.setStatus(cmd.stage() == 3 ? REVIEWED : REVIEWING);
        report.setUpdatedBy(operator);
        report.setUpdatedAt(LocalDateTime.now());
        evaluationRepository.update(report);
        opLogger.log("EVALUATION", "REVIEW", report.getId(), report.getReportCode(),
                "三级复核第 " + cmd.stage() + " 级" + (hasText(cmd.opinion()) ? "；意见：" + cmd.opinion().trim() : ""),
                Map.of("stage", cmd.stage(), "opinion", cmd.opinion()), operator);
        return report;
    }

    @Transactional
    public EvaluationReport issue(String id, String operator) {
        EvaluationReport report = requireReport(id);
        if (ISSUED.equals(report.getStatus())) {
            throw new ServiceException("AUD-EVL-409 报告已签发", 409);
        }
        if (report.getReviewStage() == null || report.getReviewStage() < 3) {
            throw new ServiceException("AUD-EVL-422 未完成三级复核不可签发", 422);
        }
        LocalDateTime now = LocalDateTime.now();
        report.setStatus(ISSUED);
        report.setIssuedAt(now);
        report.setIssuedBy(operator);
        report.setUpdatedBy(operator);
        report.setUpdatedAt(now);
        evaluationRepository.update(report);
        opLogger.log("EVALUATION", "ISSUE", report.getId(), report.getReportCode(),
                "签发评价报告：" + report.getReportName() + "（结论 " + report.getConclusion() + "）", null, operator);
        return report;
    }

    @Transactional
    public EvaluationReport revise(String id, String operator) {
        EvaluationReport source = requireReport(id);
        if (!ISSUED.equals(source.getStatus()) && !EvalReportStatus.REVISED.getCode().equals(source.getStatus())) {
            throw new ServiceException("AUD-EVL-409 仅已签发报告可生成更正版本", 409);
        }
        LocalDateTime now = LocalDateTime.now();
        int nextVersion = (source.getVersionNo() == null ? 1 : source.getVersionNo()) + 1;
        EvaluationReport report = new EvaluationReport();
        report.setId(newId());
        report.setOrgId(source.getOrgId());
        report.setOrgName(source.getOrgName());
        report.setReportCode(codeGenerator.nextEvr());
        report.setReportName(source.getReportName() + "（更正 V" + nextVersion + "）");
        report.setEvalYear(source.getEvalYear());
        report.setPeriod(source.getPeriod());
        report.setScopeText(source.getScopeText());
        report.setConclusion(source.getConclusion());
        report.setConclusionReason(source.getConclusionReason());
        report.setMajorDeficiencyCount(source.getMajorDeficiencyCount());
        report.setTotalDeficiencyCount(source.getTotalDeficiencyCount());
        report.setControlTestCount(source.getControlTestCount());
        report.setCsaItemCount(source.getCsaItemCount());
        report.setStatus(DRAFT);
        report.setReviewStage(0);
        report.setVersionNo(nextVersion);
        report.setSummaryJson(source.getSummaryJson());
        report.setRemark("更正版本 V" + nextVersion + "，基于原报告 " + source.getReportCode());
        report.setCreatedBy(operator);
        report.setCreatedAt(now);
        report.setUpdatedBy(operator);
        report.setUpdatedAt(now);
        report.setVersion(1);
        evaluationRepository.insert(report);

        List<EvaluationSection> sections = evaluationRepository.listSections(id);
        for (EvaluationSection sourceSection : sections) {
            EvaluationSection copy = new EvaluationSection();
            copy.setId(newId());
            copy.setOrgId(report.getOrgId());
            copy.setReportId(report.getId());
            copy.setSectionNo(sourceSection.getSectionNo());
            copy.setTitle(sourceSection.getTitle());
            copy.setContent(sourceSection.getContent());
            copy.setDataBlockJson(sourceSection.getDataBlockJson());
            copy.setSort(sourceSection.getSort());
            copy.setCreatedBy(operator);
            copy.setCreatedAt(now);
            copy.setUpdatedBy(operator);
            copy.setUpdatedAt(now);
            copy.setVersion(1);
            evaluationRepository.insertSection(copy);
        }
        opLogger.log("EVALUATION", "REVISE", report.getId(), report.getReportCode(),
                "生成更正版本 V" + nextVersion + "（源自 " + source.getReportCode() + "）", null, operator);
        return report;
    }

    public Map<String, Object> summaryReconcile(String id) {
        EvaluationReport report = requireReport(id);
        List<Deficiency> deficiencies = deficiencyRepository.listAllActive();
        long actualMajor = deficiencies.stream().filter(d -> DeficiencyLevel.MAJOR.getCode().equals(d.getLevel())).count();
        long actualTest = deficiencyRepository.countTestAll();
        long actualCsa = deficiencyRepository.countCsaAll();

        Map<String, Object> reportCounts = new LinkedHashMap<>();
        reportCounts.put("majorDeficiencyCount", report.getMajorDeficiencyCount());
        reportCounts.put("totalDeficiencyCount", report.getTotalDeficiencyCount());
        reportCounts.put("controlTestCount", report.getControlTestCount());
        reportCounts.put("csaItemCount", report.getCsaItemCount());

        Map<String, Object> actualCounts = new LinkedHashMap<>();
        actualCounts.put("majorDeficiencyCount", actualMajor);
        actualCounts.put("totalDeficiencyCount", deficiencies.size());
        actualCounts.put("controlTestCount", actualTest);
        actualCounts.put("csaItemCount", actualCsa);

        Map<String, Object> diff = new LinkedHashMap<>();
        diff.put("major", report.getMajorDeficiencyCount() - actualMajor);
        diff.put("total", report.getTotalDeficiencyCount() - (long) deficiencies.size());
        diff.put("test", report.getControlTestCount() - actualTest);
        diff.put("csa", report.getCsaItemCount() - actualCsa);

        boolean consistent = (long) report.getMajorDeficiencyCount() == actualMajor
                && (long) report.getTotalDeficiencyCount() == deficiencies.size()
                && (long) report.getControlTestCount() == actualTest
                && (long) report.getCsaItemCount() == actualCsa;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("reportId", report.getId());
        result.put("reportCode", report.getReportCode());
        result.put("report", reportCounts);
        result.put("actual", actualCounts);
        result.put("diff", diff);
        result.put("consistent", consistent);
        return result;
    }

    @Transactional
    public void delete(String id, String operator) {
        EvaluationReport report = requireReport(id);
        if (ISSUED.equals(report.getStatus())) {
            throw new ServiceException("AUD-EVL-409 已签发报告不可删除，如需更正请走 revise", 409);
        }
        evaluationRepository.softDelete(id);
        opLogger.log("EVALUATION", "DELETE", id, report.getReportCode(), "删除评价报告草稿：" + report.getReportName(), null, operator);
    }

    private void regenerateSections(EvaluationReport report, List<Deficiency> deficiencies,
                                   long major, long important, long general, long testCount, long csaCount,
                                   EvalConclusion conclusion, String operator) {
        List<EvaluationSection> existing = evaluationRepository.listSections(report.getId());
        for (EvaluationSection section : existing) {
            evaluationRepository.softDeleteSection(section.getId());
        }
        LocalDateTime now = LocalDateTime.now();
        List<EvaluationSection> sections = new ArrayList<>();
        sections.add(section(report, 1, "一、评价范围与依据",
                "本次评价覆盖范围：" + (hasText(report.getScopeText()) ? report.getScopeText() : "公司主要业务循环") + "。",
                Map.of("type", "scope", "orgScope", report.getScopeText()), operator, now));
        sections.add(section(report, 2, "二、缺陷认定汇总",
                "本期共认定缺陷 " + deficiencies.size() + " 项，其中重大 " + major + " 项、重要 " + important + " 项、一般 " + general + " 项。",
                Map.of("type", "deficiency_summary", "major", major, "important", important, "general", general, "total", deficiencies.size()),
                operator, now));
        sections.add(section(report, 3, "三、控制测试结论",
                "本期完成控制测试 " + testCount + " 项（数据来自控制测试台账，上游未接入时为 0）。",
                Map.of("type", "control_test", "total", testCount), operator, now));
        sections.add(section(report, 4, "四、CSA 自评结论",
                "本期 CSA 自评明细 " + csaCount + " 项（数据来自 CSA 台账，上游未接入时为 0）。",
                Map.of("type", "csa", "items", csaCount), operator, now));
        sections.add(section(report, 5, "五、评价结论",
                conclusion.getLabel() + "：" + report.getConclusionReason(),
                Map.of("type", "conclusion", "conclusion", conclusion.getCode(), "majorDeficiencyCount", major, "rule", "R-EVL-001"),
                operator, now));
        for (EvaluationSection s : sections) {
            evaluationRepository.insertSection(s);
        }
    }

    private EvaluationSection section(EvaluationReport report, int no, String title, String content,
                                      Map<String, Object> block, String operator, LocalDateTime now) {
        EvaluationSection section = new EvaluationSection();
        section.setId(newId());
        section.setOrgId(report.getOrgId());
        section.setReportId(report.getId());
        section.setSectionNo(no);
        section.setTitle(title);
        section.setContent(content);
        section.setDataBlockJson(writeJson(block));
        section.setSort(no);
        section.setCreatedBy(operator);
        section.setCreatedAt(now);
        section.setUpdatedBy(operator);
        section.setUpdatedAt(now);
        section.setVersion(1);
        return section;
    }

    private String conclusionReason(EvalConclusion conclusion, int major) {
        return switch (conclusion) {
            case INVALID -> "R-EVL-001：存在 " + major + " 项重大缺陷，内部控制整体有效性结论为无效";
            case VALID -> "R-EVL-001：无重大缺陷，内部控制整体有效性结论为有效";
            case NA -> "暂无缺陷数据，结论待定";
        };
    }

    private EvaluationReport requireReport(String id) {
        EvaluationReport report = evaluationRepository.findById(id);
        if (report == null) {
            throw new ServiceException("AUD-EVL-404 评价报告不存在", 404);
        }
        return report;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new ServiceException("AUD-EVL-500 报告快照序列化失败", 500);
        }
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}

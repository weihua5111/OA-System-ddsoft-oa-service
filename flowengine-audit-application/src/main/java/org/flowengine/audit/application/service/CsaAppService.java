package org.flowengine.audit.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.CsaQuestionCmd;
import org.flowengine.audit.application.dto.CsaResponseItem;
import org.flowengine.audit.application.dto.CsaReviewCmd;
import org.flowengine.audit.application.dto.CsaSchemeCmd;
import org.flowengine.audit.application.dto.CsaSchemeDetail;
import org.flowengine.audit.application.dto.CsaSubmitCmd;
import org.flowengine.audit.application.dto.CsaTaskCmd;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.CsaItem;
import org.flowengine.audit.domain.model.entity.CsaQuestion;
import org.flowengine.audit.domain.model.entity.CsaResponse;
import org.flowengine.audit.domain.model.entity.CsaScheme;
import org.flowengine.audit.domain.model.entity.CsaTask;
import org.flowengine.audit.domain.model.entity.Control;
import org.flowengine.audit.domain.model.enums.CsaItemStatus;
import org.flowengine.audit.domain.model.enums.CsaSchemeStatus;
import org.flowengine.audit.domain.model.enums.CsaTaskStatus;
import org.flowengine.audit.domain.model.query.CsaSchemeQuery;
import org.flowengine.audit.domain.model.query.CsaTaskQuery;
import org.flowengine.audit.domain.model.stat.CsaSummary;
import org.flowengine.audit.domain.model.stat.DimensionAvg;
import org.flowengine.audit.domain.model.stat.OrgStat;
import org.flowengine.audit.domain.repository.CsaRepository;
import org.flowengine.audit.domain.repository.ControlRepository;
import org.flowengine.audit.domain.rule.CsaRule;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * CSA 内控自评价应用服务：方案维护、批量派单、答卷填报、复核、汇总与缺陷候选清单。
 */
@Service
@RequiredArgsConstructor
public class CsaAppService {

    private final CsaRepository csaRepository;

    private final ControlRepository controlRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    // ==================== 方案 ====================

    public org.flowengine.audit.domain.model.query.PageData<CsaScheme> pageScheme(CsaSchemeQuery query) {
        return csaRepository.pageScheme(query == null ? new CsaSchemeQuery() : query);
    }

    public CsaSchemeDetail schemeDetail(String id) {
        CsaScheme scheme = requireScheme(id);
        return new CsaSchemeDetail(scheme, csaRepository.listQuestions(id), csaRepository.listTasks(id));
    }

    @Transactional
    public CsaScheme createScheme(CsaSchemeCmd cmd, String operator) {
        if (cmd == null || !hasText(cmd.name())) {
            throw new ServiceException("AUD-CSA-400 方案名称不能为空", 400);
        }
        if (cmd.assessYear() == null || cmd.assessYear() < 2000 || cmd.assessYear() > 2100) {
            throw new ServiceException("AUD-CSA-400 年度必须在 2000~2100 之间", 400);
        }
        CsaRule.validateSchemeMethod(cmd.method());
        String code = codeGenerator.nextCsaScheme();
        if (csaRepository.findSchemeByCode(code) != null) {
            throw new ServiceException("AUD-CSA-409 方案编号已存在：" + code, 409);
        }
        LocalDateTime now = LocalDateTime.now();
        CsaScheme scheme = new CsaScheme();
        scheme.setId(newId());
        scheme.setCode(code);
        apply(scheme, cmd);
        scheme.setStatus(CsaSchemeStatus.DRAFT.getCode());
        scheme.setQuestionCount(0);
        scheme.setTaskCount(0);
        scheme.setSubmittedCount(0);
        scheme.setReviewedCount(0);
        scheme.setCreatedBy(operator);
        scheme.setCreatedAt(now);
        scheme.setUpdatedBy(operator);
        scheme.setUpdatedAt(now);
        scheme.setVersion(1);
        csaRepository.insertScheme(scheme);
        opLogger.log("CSA", "SCHEME_CREATE", scheme.getId(), code, "新建 CSA 方案：" + scheme.getName(), null, operator);
        return scheme;
    }

    @Transactional
    public void updateScheme(String id, CsaSchemeCmd cmd, String operator) {
        CsaScheme scheme = requireScheme(id);
        CsaRule.assertEditable(scheme.getStatus());
        if (cmd == null) {
            throw new ServiceException("AUD-CSA-400 入参不能为空", 400);
        }
        CsaRule.validateSchemeMethod(cmd.method());
        apply(scheme, cmd);
        scheme.setUpdatedBy(operator);
        scheme.setUpdatedAt(LocalDateTime.now());
        csaRepository.updateScheme(scheme);
        opLogger.log("CSA", "SCHEME_UPDATE", id, scheme.getCode(), "修改 CSA 方案：" + scheme.getName(), null, operator);
    }

    @Transactional
    public void changeSchemeStatus(String id, String status, String operator) {
        CsaScheme scheme = requireScheme(id);
        CsaSchemeStatus target = CsaSchemeStatus.fromCode(status);
        if (target == null) {
            throw new ServiceException("AUD-CSA-400 方案状态仅支持 DRAFT/IN_PROGRESS/COMPLETED/CLOSED", 400);
        }
        scheme.setStatus(target.getCode());
        scheme.setUpdatedBy(operator);
        scheme.setUpdatedAt(LocalDateTime.now());
        csaRepository.updateScheme(scheme);
        opLogger.log("CSA", "SCHEME_STATUS", id, scheme.getCode(),
                "方案状态 " + scheme.getStatus() + " -> " + target.getCode(), null, operator);
    }

    @Transactional
    public int launch(String id, List<CsaTaskCmd> targets, String operator) {
        CsaScheme scheme = requireScheme(id);
        CsaRule.assertEditable(scheme.getStatus());
        if (targets == null || targets.isEmpty()) {
            throw new ServiceException("AUD-CSA-422 派单目标不能为空", 422);
        }
        List<CsaQuestion> questions = csaRepository.listQuestions(id);
        if (questions.isEmpty()) {
            throw new ServiceException("AUD-CSA-422 方案尚未配置问卷题目，不能派单", 422);
        }
        LocalDateTime now = LocalDateTime.now();
        int seq = csaRepository.listTasks(id).size();
        int created = 0;
        for (CsaTaskCmd target : targets) {
            if (target == null || !hasText(target.respondentOrgName())) {
                throw new ServiceException("AUD-CSA-400 派单单位不能为空", 400);
            }
            Control control = null;
            if (hasText(target.controlId())) {
                control = controlRepository.findById(target.controlId());
                if (control == null) {
                    throw new ServiceException("AUD-CSA-404 控制不存在：" + target.controlId(), 404);
                }
            }
            seq++;
            CsaTask task = new CsaTask();
            task.setId(newId());
            task.setSchemeId(scheme.getId());
            task.setSchemeCode(scheme.getCode());
            task.setTaskNo(String.format("T-%02d", seq));
            task.setRespondentOrgId(target.respondentOrgId());
            task.setRespondentOrgName(target.respondentOrgName());
            task.setProcessName(target.processName());
            if (control != null) {
                task.setControlId(control.getId());
                task.setControlCode(control.getCode());
                task.setControlName(control.getName());
            } else {
                task.setControlId(target.controlId());
            }
            task.setRespondentId(target.respondentId());
            task.setRespondentName(target.respondentName());
            task.setReviewerId(target.reviewerId());
            task.setReviewerName(target.reviewerName());
            task.setStatus(CsaTaskStatus.DRAFT.getCode());
            task.setQuestionCount(questions.size());
            task.setAnsweredCount(0);
            task.setCreatedBy(operator);
            task.setCreatedAt(now);
            task.setUpdatedBy(operator);
            task.setUpdatedAt(now);
            task.setVersion(1);
            csaRepository.insertTask(task);
            created++;
        }
        scheme.setTaskCount(csaRepository.listTasks(id).size());
        scheme.setStatus(CsaSchemeStatus.IN_PROGRESS.getCode());
        scheme.setUpdatedBy(operator);
        scheme.setUpdatedAt(now);
        csaRepository.updateScheme(scheme);
        opLogger.log("CSA", "LAUNCH", id, scheme.getCode(), "批量派单生成 " + created + " 个自评任务", null, operator);
        return created;
    }

    // ==================== 题目 ====================

    public List<CsaQuestion> listQuestions(String schemeId) {
        return csaRepository.listQuestions(schemeId);
    }

    @Transactional
    public CsaQuestion saveQuestion(String schemeId, CsaQuestionCmd cmd, String operator) {
        requireScheme(schemeId);
        CsaRule.assertEditable(csaRepository.findSchemeById(schemeId).getStatus());
        if (cmd == null || !hasText(cmd.title())) {
            throw new ServiceException("AUD-CSA-400 题面不能为空", 400);
        }
        LocalDateTime now = LocalDateTime.now();
        CsaQuestion question;
        boolean creating = !hasText(cmd.id());
        if (creating) {
            question = new CsaQuestion();
            question.setId(newId());
            question.setSchemeId(schemeId);
            question.setCreatedBy(operator);
            question.setCreatedAt(now);
            question.setVersion(1);
        } else {
            question = csaRepository.findQuestionById(cmd.id());
            if (question == null || !schemeId.equals(question.getSchemeId())) {
                throw new ServiceException("AUD-CSA-404 题目不存在", 404);
            }
        }
        question.setCode(hasText(cmd.code()) ? cmd.code().trim() : "Q-" + String.format("%02d", questionCount(schemeId) + 1));
        question.setDimension(cmd.dimension());
        question.setTitle(cmd.title().trim());
        question.setDescription(cmd.description());
        question.setWeight(cmd.weight() == null ? BigDecimal.ONE : cmd.weight());
        question.setScoreStd(cmd.scoreStd());
        question.setEvidenceRequired(cmd.evidenceRequired() == null ? 0 : cmd.evidenceRequired());
        question.setEvidenceDesc(cmd.evidenceDesc());
        question.setRiskId(cmd.riskId());
        question.setControlId(cmd.controlId());
        question.setSort(cmd.sort() == null ? 0 : cmd.sort());
        question.setStatus(hasText(cmd.status()) ? cmd.status() : "ENABLE");
        CsaRule.validateQuestion(question);
        question.setUpdatedBy(operator);
        question.setUpdatedAt(now);
        if (creating) {
            csaRepository.insertQuestion(question);
        } else {
            csaRepository.updateQuestion(question);
        }
        CsaScheme scheme = csaRepository.findSchemeById(schemeId);
        scheme.setQuestionCount(questionCount(schemeId));
        scheme.setUpdatedAt(LocalDateTime.now());
        csaRepository.updateScheme(scheme);
        opLogger.log("CSA", "QUESTION_SAVE", question.getId(), question.getCode(),
                (creating ? "新增" : "修改") + " CSA 题目：" + question.getTitle(), null, operator);
        return question;
    }

    @Transactional
    public void deleteQuestion(String id, String operator) {
        CsaQuestion question = csaRepository.findQuestionById(id);
        if (question == null) {
            throw new ServiceException("AUD-CSA-404 题目不存在", 404);
        }
        CsaRule.assertEditable(csaRepository.findSchemeById(question.getSchemeId()).getStatus());
        csaRepository.softDeleteQuestion(id);
        opLogger.log("CSA", "QUESTION_DELETE", id, question.getCode(), "删除 CSA 题目：" + question.getTitle(), null, operator);
    }

    // ==================== 任务 ====================

    public org.flowengine.audit.domain.model.query.PageData<CsaTask> pageTask(CsaTaskQuery query) {
        return csaRepository.pageTask(query == null ? new CsaTaskQuery() : query);
    }

    public CsaTask taskDetail(String id) {
        return requireTask(id);
    }

    public List<CsaResponse> listResponses(String taskId) {
        return csaRepository.listResponses(taskId);
    }

    @Transactional
    public CsaTask draftTask(String id, CsaSubmitCmd cmd, String operator) {
        CsaTask task = requireTask(id);
        if (CsaTaskStatus.REVIEWED.getCode().equals(task.getStatus())) {
            throw new ServiceException("AUD-CSA-409 已复核的任务不可再保存草稿", 409);
        }
        upsertResponses(task, cmd, false, operator);
        task.setUpdatedBy(operator);
        task.setUpdatedAt(LocalDateTime.now());
        csaRepository.updateTask(task);
        return task;
    }

    @Transactional
    public CsaTask submitTask(String id, CsaSubmitCmd cmd, String operator) {
        CsaTask task = requireTask(id);
        if (CsaTaskStatus.REVIEWED.getCode().equals(task.getStatus())) {
            throw new ServiceException("AUD-CSA-409 已复核的任务不可重复提交", 409);
        }
        if (cmd == null || cmd.responses() == null || cmd.responses().isEmpty()) {
            throw new ServiceException("AUD-CSA-422 提交答卷不能为空", 422);
        }
        // 低分题（评分 < 4）必须附证据
        for (CsaResponseItem item : cmd.responses()) {
            CsaRule.assertScoreValid(item.score());
            if (CsaRule.isLowScore(item.score()) && !hasText(item.evidenceIds())) {
                throw new ServiceException("AUD-CSA-422 评分低于 4 分的题目必须填写证据编号", 422);
            }
        }
        List<CsaResponse> responses = upsertResponses(task, cmd, true, operator);
        BigDecimal total = average(responses.stream().map(CsaResponse::getScore).toList());
        task.setTotalScore(total);
        task.setAnsweredCount(responses.size());
        task.setStatus(CsaTaskStatus.SUBMITTED.getCode());
        task.setSubmittedAt(LocalDateTime.now());
        task.setUpdatedBy(operator);
        task.setUpdatedAt(LocalDateTime.now());
        csaRepository.updateTask(task);
        generateLowScoreItems(task, responses, operator);
        refreshSchemeCounters(task.getSchemeId());
        opLogger.log("CSA", "TASK_SUBMIT", id, task.getTaskNo(), "提交自评任务：" + task.getControlName(), null, operator);
        return task;
    }

    @Transactional
    public CsaTask reviewTask(String id, CsaReviewCmd cmd, String operator) {
        CsaTask task = requireTask(id);
        if (!CsaTaskStatus.SUBMITTED.getCode().equals(task.getStatus())) {
            throw new ServiceException("AUD-CSA-409 仅已提交的任务可复核", 409);
        }
        boolean approved = cmd != null && Boolean.TRUE.equals(cmd.approved());
        LocalDateTime now = LocalDateTime.now();
        if (approved) {
            task.setStatus(CsaTaskStatus.REVIEWED.getCode());
            task.setReviewedAt(now);
        } else {
            task.setStatus(CsaTaskStatus.RETURNED.getCode());
        }
        task.setReviewComment(cmd == null ? null : cmd.comment());
        task.setReviewerId(operator);
        task.setReviewerName(operator);
        task.setUpdatedBy(operator);
        task.setUpdatedAt(now);
        csaRepository.updateTask(task);
        refreshSchemeCounters(task.getSchemeId());
        opLogger.log("CSA", "TASK_REVIEW", id, task.getTaskNo(),
                approved ? "复核通过" : "退回修改", Map.of("comment", task.getReviewComment()), operator);
        return task;
    }

    // ==================== 汇总与候选 ====================

    public CsaSummary summary(String schemeId) {
        requireScheme(schemeId);
        List<CsaTask> tasks = csaRepository.listTasks(schemeId);
        List<CsaResponse> responses = csaRepository.listResponsesByScheme(schemeId);
        int total = tasks.size();
        int submitted = (int) tasks.stream().filter(t -> !CsaTaskStatus.DRAFT.getCode().equals(t.getStatus())
                && !CsaTaskStatus.RETURNED.getCode().equals(t.getStatus())).count();
        int reviewed = (int) tasks.stream().filter(t -> CsaTaskStatus.REVIEWED.getCode().equals(t.getStatus())).count();

        CsaSummary summary = new CsaSummary();
        summary.setSchemeId(schemeId);
        summary.setTotalTasks(total);
        summary.setSubmittedTasks(submitted);
        summary.setReviewedTasks(reviewed);
        summary.setCompletionRate(CsaRule.rate(submitted, total));
        summary.setReviewedRate(CsaRule.rate(reviewed, total));
        summary.setAvgScore(avgScore(responses));
        summary.setLowScoreCount((int) responses.stream().filter(r -> CsaRule.isLowScore(r.getScore())).count());
        summary.setDimensionAvgs(dimensionAvgs(responses));
        summary.setByOrg(orgStats(tasks));
        return summary;
    }

    public List<CsaItem> issueCandidates() {
        return csaRepository.listItemCandidates(CsaItemStatus.PENDING_DEFICIENCY.getCode());
    }

    // ==================== 内部辅助 ====================

    private List<CsaResponse> upsertResponses(CsaTask task, CsaSubmitCmd cmd, boolean strict, String operator) {
        if (cmd == null || cmd.responses() == null) {
            return List.of();
        }
        LocalDateTime now = LocalDateTime.now();
        List<CsaResponse> saved = new ArrayList<>();
        for (CsaResponseItem item : cmd.responses()) {
            if (strict) {
                CsaRule.assertScoreValid(item.score());
            }
            CsaResponse existing = csaRepository.findResponseByTaskAndQuestion(task.getId(), item.questionId());
            CsaResponse response = existing == null ? new CsaResponse() : existing;
            if (existing == null) {
                response.setId(newId());
                response.setSchemeId(task.getSchemeId());
                response.setTaskId(task.getId());
                response.setQuestionId(item.questionId());
                response.setCreatedBy(operator);
                response.setCreatedAt(now);
                response.setVersion(1);
            }
            CsaQuestion question = csaRepository.findQuestionById(item.questionId());
            response.setQuestionTitle(question == null ? null : question.getTitle());
            response.setDimension(question == null ? null : question.getDimension());
            response.setScore(item.score());
            response.setEvidenceIds(item.evidenceIds());
            response.setComment(item.comment());
            response.setRespondedAt(now);
            response.setUpdatedBy(operator);
            response.setUpdatedAt(now);
            if (existing == null) {
                csaRepository.insertResponse(response);
            } else {
                csaRepository.updateResponse(response);
            }
            saved.add(response);
        }
        return saved;
    }

    private void generateLowScoreItems(CsaTask task, List<CsaResponse> responses, String operator) {
        List<CsaItem> existing = csaRepository.listItems(task.getSchemeId());
        for (CsaResponse response : responses) {
            if (!CsaRule.isLowScore(response.getScore())) {
                continue;
            }
            boolean duplicated = existing.stream().anyMatch(i -> response.getId().equals(i.getResponseId()));
            if (duplicated) {
                continue;
            }
            CsaItem item = new CsaItem();
            item.setId(newId());
            item.setSchemeId(task.getSchemeId());
            item.setTaskId(task.getId());
            item.setResponseId(response.getId());
            item.setQuestionId(response.getQuestionId());
            item.setQuestionTitle(response.getQuestionTitle());
            item.setItemType("LOW_SCORE");
            item.setScore(response.getScore());
            item.setStatus(CsaItemStatus.PENDING_DEFICIENCY.getCode());
            item.setOwnerId(task.getRespondentId());
            item.setOwnerName(task.getRespondentName());
            item.setDescription("自评任务 " + task.getTaskNo() + " 低分题（评分 " + response.getScore() + "），待转化为缺陷候选");
            item.setCreatedBy(operator);
            item.setCreatedAt(LocalDateTime.now());
            item.setVersion(1);
            csaRepository.insertItem(item);
        }
    }

    private void refreshSchemeCounters(String schemeId) {
        CsaScheme scheme = csaRepository.findSchemeById(schemeId);
        if (scheme == null) {
            return;
        }
        List<CsaTask> tasks = csaRepository.listTasks(schemeId);
        int submitted = (int) tasks.stream().filter(t -> !CsaTaskStatus.DRAFT.getCode().equals(t.getStatus())
                && !CsaTaskStatus.RETURNED.getCode().equals(t.getStatus())).count();
        int reviewed = (int) tasks.stream().filter(t -> CsaTaskStatus.REVIEWED.getCode().equals(t.getStatus())).count();
        scheme.setTaskCount(tasks.size());
        scheme.setSubmittedCount(submitted);
        scheme.setReviewedCount(reviewed);
        scheme.setUpdatedAt(LocalDateTime.now());
        csaRepository.updateScheme(scheme);
    }

    private void apply(CsaScheme scheme, CsaSchemeCmd cmd) {
        scheme.setName(cmd.name().trim());
        scheme.setAssessYear(cmd.assessYear());
        scheme.setPeriodStart(cmd.periodStart());
        scheme.setPeriodEnd(cmd.periodEnd());
        scheme.setScope(cmd.scope());
        scheme.setMethod(hasText(cmd.method()) ? cmd.method().trim() : "QUESTIONNAIRE");
        scheme.setScopeOrgs(cmd.scopeOrgs());
        scheme.setScopeProcesses(cmd.scopeProcesses());
        scheme.setWorkGroup(cmd.workGroup());
        scheme.setOwnerId(cmd.ownerId());
        scheme.setOwnerName(cmd.ownerName());
        scheme.setPlannedStart(cmd.plannedStart());
        scheme.setPlannedEnd(cmd.plannedEnd());
        scheme.setRemark(cmd.remark());
    }

    private CsaScheme requireScheme(String id) {
        CsaScheme scheme = csaRepository.findSchemeById(id);
        if (scheme == null) {
            throw new ServiceException("AUD-CSA-404 方案不存在", 404);
        }
        return scheme;
    }

    private CsaTask requireTask(String id) {
        CsaTask task = csaRepository.findTaskById(id);
        if (task == null) {
            throw new ServiceException("AUD-CSA-404 自评任务不存在", 404);
        }
        return task;
    }

    private int questionCount(String schemeId) {
        return csaRepository.listQuestions(schemeId).size();
    }

    private BigDecimal avgScore(List<CsaResponse> responses) {
        if (responses.isEmpty()) {
            return null;
        }
        return average(responses.stream().map(CsaResponse::getScore).toList());
    }

    private static BigDecimal average(List<BigDecimal> scores) {
        if (scores == null || scores.isEmpty()) {
            return null;
        }
        BigDecimal sum = BigDecimal.ZERO;
        int n = 0;
        for (BigDecimal s : scores) {
            if (s != null) {
                sum = sum.add(s);
                n++;
            }
        }
        if (n == 0) {
            return null;
        }
        return sum.divide(BigDecimal.valueOf(n), 1, RoundingMode.HALF_UP);
    }

    private List<DimensionAvg> dimensionAvgs(List<CsaResponse> responses) {
        Map<String, List<BigDecimal>> grouped = new LinkedHashMap<>();
        for (CsaResponse r : responses) {
            grouped.computeIfAbsent(r.getDimension() == null ? "UNKNOWN" : r.getDimension(), k -> new ArrayList<>()).add(r.getScore());
        }
        List<DimensionAvg> result = new ArrayList<>();
        grouped.forEach((dim, scores) -> result.add(new DimensionAvg(dim, average(scores), scores.size())));
        return result;
    }

    private List<OrgStat> orgStats(List<CsaTask> tasks) {
        Map<String, List<CsaTask>> grouped = new LinkedHashMap<>();
        for (CsaTask t : tasks) {
            grouped.computeIfAbsent(t.getRespondentOrgName() == null ? "未分配" : t.getRespondentOrgName(), k -> new ArrayList<>()).add(t);
        }
        List<OrgStat> result = new ArrayList<>();
        grouped.forEach((org, list) -> {
            int submitted = (int) list.stream().filter(t -> !CsaTaskStatus.DRAFT.getCode().equals(t.getStatus())
                    && !CsaTaskStatus.RETURNED.getCode().equals(t.getStatus())).count();
            BigDecimal avg = average(list.stream().map(CsaTask::getTotalScore).toList());
            result.add(new OrgStat(org, list.size(), submitted, avg));
        });
        return result;
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}

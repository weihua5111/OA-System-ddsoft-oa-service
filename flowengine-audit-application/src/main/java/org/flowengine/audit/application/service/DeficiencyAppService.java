package org.flowengine.audit.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.ActionVerifyCmd;
import org.flowengine.audit.application.dto.DeficiencyActionCmd;
import org.flowengine.audit.application.dto.DeficiencyCertifyCmd;
import org.flowengine.audit.application.dto.DeficiencyCmd;
import org.flowengine.audit.application.dto.DeficiencyDetail;
import org.flowengine.audit.application.dto.DeficiencyGradeCmd;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.Deficiency;
import org.flowengine.audit.domain.model.entity.DeficiencyAction;
import org.flowengine.audit.domain.model.enums.DeficiencyLevel;
import org.flowengine.audit.domain.model.enums.DeficiencySource;
import org.flowengine.audit.domain.model.enums.DeficiencyStatus;
import org.flowengine.audit.domain.model.query.DeficiencyQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.stat.DeficiencyCandidate;
import org.flowengine.audit.domain.repository.DeficiencyRepository;
import org.flowengine.audit.domain.rule.DeficiencyDeadlineRule;
import org.flowengine.audit.domain.rule.DeficiencyGradeResult;
import org.flowengine.audit.domain.rule.DeficiencyGradingRule;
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
 * 缺陷认定应用服务：三维定级、认定审批（重大缺陷必须走审批动作）、整改跟踪、超期升级、测试/CSA 候选转化。
 */
@Service
@RequiredArgsConstructor
public class DeficiencyAppService {

    private static final String DRAFT = DeficiencyStatus.DRAFT.getCode();
    private static final String CERTIFIED = DeficiencyStatus.CERTIFIED.getCode();
    private static final String RECTIFYING = DeficiencyStatus.RECTIFYING.getCode();
    private static final String CLOSED = DeficiencyStatus.CLOSED.getCode();
    private static final String ESCALATED = DeficiencyStatus.ESCALATED.getCode();

    private final DeficiencyRepository deficiencyRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    private final ObjectMapper objectMapper;

    public PageData<Deficiency> page(DeficiencyQuery query) {
        return deficiencyRepository.page(query == null ? new DeficiencyQuery() : query);
    }

    public DeficiencyDetail detail(String id) {
        Deficiency deficiency = load(id);
        return new DeficiencyDetail(deficiency, deficiencyRepository.listActions(id));
    }

    public DeficiencyGradeResult grade(DeficiencyGradeCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("AUD-DEF-400 定级入参不能为空", 400);
        }
        return DeficiencyGradingRule.grade(cmd.impactAmount(), cmd.natureScore(), cmd.likelihoodScore());
    }

    @Transactional
    public Deficiency create(DeficiencyCmd cmd, String operator) {
        if (cmd == null || !hasText(cmd.title())) {
            throw new ServiceException("AUD-DEF-400 缺陷标题不能为空", 400);
        }
        DeficiencyGradeResult result = grade(new DeficiencyGradeCmd(cmd.impactAmount(), cmd.natureScore(), cmd.likelihoodScore()));
        String source = hasText(cmd.source()) ? cmd.source().trim() : DeficiencySource.MANUAL.getCode();
        if (DeficiencySource.fromCode(source) == null) {
            throw new ServiceException("AUD-DEF-400 缺陷来源仅支持 TEST/CSA/EXTERNAL/MANUAL", 400);
        }
        String code = hasText(cmd.code()) ? cmd.code().trim() : codeGenerator.nextDef();
        if (deficiencyRepository.findByCode(code) != null) {
            throw new ServiceException("AUD-DEF-409 缺陷编码已存在：" + code, 409);
        }
        LocalDateTime now = LocalDateTime.now();
        Deficiency deficiency = new Deficiency();
        deficiency.setId(newId());
        deficiency.setOrgId(cmd.orgId());
        deficiency.setOrgName(cmd.orgName());
        deficiency.setCode(code);
        deficiency.setTitle(cmd.title().trim());
        deficiency.setLevel(result.levelCode());
        deficiency.setSource(source);
        deficiency.setSourceRefId(cmd.sourceRefId());
        deficiency.setSourceRefType(hasText(cmd.sourceRefType()) ? cmd.sourceRefType() : source);
        deficiency.setControlId(cmd.controlId());
        deficiency.setControlName(cmd.controlName());
        deficiency.setRiskId(cmd.riskId());
        deficiency.setRiskName(cmd.riskName());
        deficiency.setPeriod(cmd.period());
        deficiency.setCause(cmd.cause());
        deficiency.setConsequence(cmd.consequence());
        deficiency.setBasis(cmd.basis());
        deficiency.setImpactAmount(result.impactAmount());
        deficiency.setNatureScore(result.nature());
        deficiency.setLikelihoodScore(result.likelihood());
        deficiency.setGradeScore(result.totalScore());
        deficiency.setGradeEvidenceJson(writeJson(result));
        deficiency.setStatus(DRAFT);
        deficiency.setReviewStatus("PENDING");
        deficiency.setOwnerId(cmd.ownerId());
        deficiency.setOwnerName(cmd.ownerName());
        deficiency.setOwnerDept(cmd.ownerDept());
        deficiency.setReportId(cmd.reportId());
        deficiency.setIsOverdue(0);
        deficiency.setIsEscalated(0);
        deficiency.setRemark(cmd.remark());
        deficiency.setCreatedBy(operator);
        deficiency.setCreatedAt(now);
        deficiency.setUpdatedBy(operator);
        deficiency.setUpdatedAt(now);
        deficiency.setVersion(1);
        deficiencyRepository.insert(deficiency);
        opLogger.log("DEFICIENCY", "CREATE", deficiency.getId(), code,
                "新增缺陷草稿：" + deficiency.getTitle() + "（" + result.levelLabel() + "，定级分 " + result.totalScore() + "）",
                snapshot(deficiency), operator);
        return deficiency;
    }

    @Transactional
    public void update(String id, DeficiencyCmd cmd, String operator) {
        Deficiency deficiency = load(id);
        if (CLOSED.equals(deficiency.getStatus()) || ESCALATED.equals(deficiency.getStatus())) {
            throw new ServiceException("AUD-DEF-409 已关闭或已升级的缺陷不可修改", 409);
        }
        if (cmd == null || !hasText(cmd.title())) {
            throw new ServiceException("AUD-DEF-400 缺陷标题不能为空", 400);
        }
        DeficiencyGradeResult result = grade(new DeficiencyGradeCmd(cmd.impactAmount(), cmd.natureScore(), cmd.likelihoodScore()));
        deficiency.setTitle(cmd.title().trim());
        deficiency.setControlId(cmd.controlId());
        deficiency.setControlName(cmd.controlName());
        deficiency.setRiskId(cmd.riskId());
        deficiency.setRiskName(cmd.riskName());
        deficiency.setPeriod(cmd.period());
        deficiency.setCause(cmd.cause());
        deficiency.setConsequence(cmd.consequence());
        deficiency.setBasis(cmd.basis());
        deficiency.setImpactAmount(result.impactAmount());
        deficiency.setNatureScore(result.nature());
        deficiency.setLikelihoodScore(result.likelihood());
        deficiency.setGradeScore(result.totalScore());
        deficiency.setGradeEvidenceJson(writeJson(result));
        deficiency.setLevel(result.levelCode());
        deficiency.setOwnerId(cmd.ownerId());
        deficiency.setOwnerName(cmd.ownerName());
        deficiency.setOwnerDept(cmd.ownerDept());
        deficiency.setRemark(cmd.remark());
        deficiency.setUpdatedBy(operator);
        deficiency.setUpdatedAt(LocalDateTime.now());
        deficiencyRepository.update(deficiency);
        opLogger.log("DEFICIENCY", "UPDATE", id, deficiency.getCode(), "修改缺陷：" + deficiency.getTitle(),
                snapshot(deficiency), operator);
    }

    @Transactional
    public void delete(String id, String operator) {
        Deficiency deficiency = load(id);
        if (!DRAFT.equals(deficiency.getStatus())) {
            throw new ServiceException("AUD-DEF-409 仅草稿状态的缺陷可删除", 409);
        }
        deficiencyRepository.softDelete(id);
        opLogger.log("DEFICIENCY", "DELETE", id, deficiency.getCode(), "删除缺陷：" + deficiency.getTitle(),
                snapshot(deficiency), operator);
    }

    @Transactional
    public Deficiency certify(String id, DeficiencyCertifyCmd cmd, String operator) {
        Deficiency deficiency = load(id);
        if (cmd == null || cmd.approved() == null) {
            throw new ServiceException("AUD-DEF-400 审批结论（同意/驳回）不能为空", 400);
        }
        boolean major = DeficiencyLevel.MAJOR.getCode().equals(deficiency.getLevel());
        if (major && !hasText(cmd.opinion())) {
            throw new ServiceException("AUD-DEF-422 重大缺陷认定必须填写审批意见，不可省略审批动作", 422);
        }
        LocalDateTime now = LocalDateTime.now();
        if (Boolean.TRUE.equals(cmd.approved())) {
            deficiency.setReviewStatus("APPROVED");
            deficiency.setStatus(CERTIFIED);
            deficiency.setCertifiedAt(now);
            deficiency.setCertifiedBy(operator);
            deficiency.setDeadline(DeficiencyDeadlineRule.deadline(deficiency.getLevel(), now));
            deficiency.setIsOverdue(DeficiencyDeadlineRule.isOverdue(deficiency.getDeadline(), now) ? 1 : 0);
        } else {
            deficiency.setReviewStatus("REJECTED");
            deficiency.setStatus(DRAFT);
        }
        deficiency.setUpdatedBy(operator);
        deficiency.setUpdatedAt(now);
        deficiencyRepository.update(deficiency);
        opLogger.log("DEFICIENCY", "CERTIFY", id, deficiency.getCode(),
                "缺陷认定审批：" + (Boolean.TRUE.equals(cmd.approved()) ? "通过" : "驳回")
                        + (hasText(cmd.opinion()) ? "；意见：" + cmd.opinion().trim() : ""),
                Map.of("approved", cmd.approved(), "opinion", cmd.opinion()), operator);
        return deficiency;
    }

    @Transactional
    public DeficiencyAction saveAction(DeficiencyActionCmd cmd, String operator) {
        if (cmd == null || !hasText(cmd.deficiencyId())) {
            throw new ServiceException("AUD-DEF-400 缺陷 ID 不能为空", 400);
        }
        Deficiency deficiency = load(cmd.deficiencyId());
        if (CLOSED.equals(deficiency.getStatus()) || ESCALATED.equals(deficiency.getStatus())) {
            throw new ServiceException("AUD-DEF-409 已关闭或已升级的缺陷不可维护整改措施", 409);
        }
        if (!hasText(cmd.measure())) {
            throw new ServiceException("AUD-DEF-422 整改措施不能为空", 422);
        }
        DeficiencyAction action;
        LocalDateTime now = LocalDateTime.now();
        if (hasText(cmd.id())) {
            action = deficiencyRepository.findActionById(cmd.id());
            if (action == null || !deficiency.getId().equals(action.getDeficiencyId())) {
                throw new ServiceException("AUD-DEF-404 整改措施不存在", 404);
            }
        } else {
            action = new DeficiencyAction();
            action.setId(newId());
            action.setDeficiencyId(deficiency.getId());
            action.setOrgId(deficiency.getOrgId());
            action.setStatus("PENDING");
            action.setProgress(0);
            action.setCreatedBy(operator);
            action.setCreatedAt(now);
            action.setVersion(1);
        }
        action.setMeasure(cmd.measure().trim());
        action.setOwnerId(cmd.ownerId());
        action.setOwnerName(cmd.ownerName());
        action.setOwnerDept(cmd.ownerDept());
        action.setDeadline(cmd.deadline());
        action.setProgress(cmd.progress() == null ? action.getProgress() : cmd.progress());
        action.setEvidence(cmd.evidence());
        action.setSort(cmd.sort() == null ? (action.getSort() == null ? 0 : action.getSort()) : cmd.sort());
        action.setUpdatedBy(operator);
        action.setUpdatedAt(now);
        if (hasText(cmd.id())) {
            deficiencyRepository.updateAction(action);
        } else {
            deficiencyRepository.insertAction(action);
        }
        opLogger.log("DEFICIENCY", "ACTION_SAVE", action.getId(), deficiency.getCode(),
                "保存整改措施：" + action.getMeasure(), null, operator);
        return action;
    }

    @Transactional
    public DeficiencyAction verifyAction(String actionId, ActionVerifyCmd cmd, String operator) {
        DeficiencyAction action = deficiencyRepository.findActionById(actionId);
        if (action == null) {
            throw new ServiceException("AUD-DEF-404 整改措施不存在", 404);
        }
        if (cmd == null || !hasText(cmd.conclusion())) {
            throw new ServiceException("AUD-DEF-400 验证结论不能为空", 400);
        }
        action.setStatus("VERIFIED");
        action.setVerifyConclusion(cmd.conclusion().trim());
        action.setVerifyNote(cmd.note());
        action.setVerifiedBy(operator);
        action.setVerifiedAt(LocalDateTime.now());
        action.setUpdatedBy(operator);
        action.setUpdatedAt(LocalDateTime.now());
        deficiencyRepository.updateAction(action);
        opLogger.log("DEFICIENCY", "ACTION_VERIFY", actionId, action.getDeficiencyId(),
                "整改措施验证：" + cmd.conclusion(), Map.of("note", cmd.note()), operator);
        return action;
    }

    @Transactional
    public Deficiency close(String id, String operator) {
        Deficiency deficiency = load(id);
        if (CLOSED.equals(deficiency.getStatus())) {
            throw new ServiceException("AUD-DEF-409 缺陷已关闭", 409);
        }
        List<DeficiencyAction> actions = deficiencyRepository.listActions(id);
        if (actions.isEmpty() || actions.stream().anyMatch(a -> !"DONE".equals(a.getStatus()) && !"VERIFIED".equals(a.getStatus()))) {
            throw new ServiceException("AUD-DEF-422 存在未完成或未验证的整改措施，不可关闭", 422);
        }
        deficiency.setStatus(CLOSED);
        deficiency.setClosedAt(LocalDateTime.now());
        deficiency.setUpdatedBy(operator);
        deficiency.setUpdatedAt(LocalDateTime.now());
        deficiencyRepository.update(deficiency);
        opLogger.log("DEFICIENCY", "CLOSE", id, deficiency.getCode(), "关闭缺陷：" + deficiency.getTitle(), null, operator);
        return deficiency;
    }

    @Transactional
    public List<Deficiency> escalate(String operator) {
        LocalDateTime now = LocalDateTime.now();
        List<Deficiency> escalated = new ArrayList<>();
        for (Deficiency deficiency : deficiencyRepository.listAllActive()) {
            if (CLOSED.equals(deficiency.getStatus()) || ESCALATED.equals(deficiency.getStatus())) {
                continue;
            }
            boolean overdue = DeficiencyDeadlineRule.isOverdue(deficiency.getDeadline(), now);
            if (overdue && !Integer.valueOf(1).equals(deficiency.getIsEscalated())) {
                deficiency.setIsOverdue(1);
                deficiency.setIsEscalated(1);
                deficiency.setStatus(ESCALATED);
                deficiency.setUpdatedBy(operator);
                deficiency.setUpdatedAt(now);
                deficiencyRepository.update(deficiency);
                escalated.add(deficiency);
                opLogger.log("DEFICIENCY", "ESCALATE", deficiency.getId(), deficiency.getCode(),
                        "缺陷整改超期升级：" + deficiency.getTitle(),
                        Map.of("deadline", String.valueOf(deficiency.getDeadline())), operator);
            } else if (overdue) {
                deficiency.setIsOverdue(1);
                deficiencyRepository.update(deficiency);
            }
        }
        return escalated;
    }

    @Transactional
    public Deficiency fromTest(String testId, String operator) {
        if (!hasText(testId)) {
            throw new ServiceException("AUD-DEF-400 测试记录 ID 不能为空", 400);
        }
        DeficiencyCandidate candidate = deficiencyRepository.listTestCandidates().stream()
                .filter(c -> testId.equals(c.sourceRefId()))
                .findFirst()
                .orElseThrow(() -> new ServiceException("AUD-DEF-404 未找到对应的控制测试候选：" + testId, 404));
        if (hasText(candidate.deficiencyId())) {
            Deficiency existing = deficiencyRepository.findById(candidate.deficiencyId());
            if (existing != null) {
                return existing;
            }
        }
        Deficiency deficiency = create(fromCandidateCmd(candidate), operator);
        deficiencyRepository.markTestConverted(testId, deficiency.getId());
        return deficiency;
    }

    @Transactional
    public Deficiency fromCsa(String csaItemId, String operator) {
        if (!hasText(csaItemId)) {
            throw new ServiceException("AUD-DEF-400 CSA 明细 ID 不能为空", 400);
        }
        DeficiencyCandidate candidate = deficiencyRepository.listCsaCandidates().stream()
                .filter(c -> csaItemId.equals(c.sourceRefId()))
                .findFirst()
                .orElseThrow(() -> new ServiceException("AUD-DEF-404 未找到对应的 CSA 候选：" + csaItemId, 404));
        if (hasText(candidate.deficiencyId())) {
            Deficiency existing = deficiencyRepository.findById(candidate.deficiencyId());
            if (existing != null) {
                return existing;
            }
        }
        Deficiency deficiency = create(fromCandidateCmd(candidate), operator);
        deficiencyRepository.markCsaConverted(csaItemId, deficiency.getId());
        return deficiency;
    }

    public List<DeficiencyCandidate> candidates() {
        List<DeficiencyCandidate> all = new ArrayList<>();
        all.addAll(deficiencyRepository.listTestCandidates());
        all.addAll(deficiencyRepository.listCsaCandidates());
        return all;
    }

    private DeficiencyCmd fromCandidateCmd(DeficiencyCandidate candidate) {
        return new DeficiencyCmd(
                null,
                candidate.title(),
                null,
                candidate.source(),
                candidate.sourceRefId(),
                candidate.sourceRefType(),
                candidate.controlId(),
                candidate.controlName(),
                null,
                candidate.riskName(),
                null,
                null,
                null,
                null,
                null,
                candidate.score() == null ? 3 : candidate.score(),
                3,
                null,
                null,
                null,
                null,
                null,
                null,
                "由" + (DeficiencySource.TEST.getCode().equals(candidate.source()) ? "控制测试" : "CSA 自评") + "候选转化");
    }

    private Deficiency load(String id) {
        Deficiency deficiency = deficiencyRepository.findById(id);
        if (deficiency == null) {
            throw new ServiceException("AUD-DEF-404 缺陷不存在", 404);
        }
        return deficiency;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new ServiceException("AUD-DEF-500 定级证据序列化失败", 500);
        }
    }

    private static Map<String, Object> snapshot(Deficiency deficiency) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("code", deficiency.getCode());
        map.put("level", deficiency.getLevel());
        map.put("source", deficiency.getSource());
        map.put("status", deficiency.getStatus());
        map.put("gradeScore", deficiency.getGradeScore());
        map.put("deadline", deficiency.getDeadline());
        return map;
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}

package org.flowengine.hr.application.talent.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrMasks;
import org.flowengine.hr.application.talent.service.OfferEffectService;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import org.flowengine.hr.domain.core.entity.HrTalent;
import org.flowengine.hr.domain.core.entity.HrTalentFollow;
import org.flowengine.hr.domain.core.repository.HrOnboardingRepository;
import org.flowengine.hr.domain.core.repository.HrTalentFollowRepository;
import org.flowengine.hr.domain.core.repository.HrTalentRepository;
import org.flowengine.hr.domain.talent.entity.HrCandidate;
import org.flowengine.hr.domain.talent.entity.HrJobPosting;
import org.flowengine.hr.domain.talent.entity.HrOffer;
import org.flowengine.hr.domain.talent.entity.HrRecruitDemand;
import org.flowengine.hr.domain.talent.repository.HrCandidateRepository;
import org.flowengine.hr.domain.talent.repository.HrJobPostingRepository;
import org.flowengine.hr.domain.talent.repository.HrOfferRepository;
import org.flowengine.hr.domain.talent.repository.HrRecruitDemandRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Offer 跨域联动服务实现（前端 talent-effects.ts acceptOffer/depositOfferTalent + offer.vue
 * offerAction 状态机同语义，单事务原子写入：前置校验全部先于写入，冲突/失败零写入）。
 * 20261117-chenweihua：
 * - accept：sent→accepted + 入职投影（幂等键只认 candidateId，不依赖手机/姓名投影——OFR4/OB1
 *   双投影口径）；既有待入职按 Offer 真源同步预填（值未变零写入，防重复 accept 刷留痕），
 *   effected 复用不回改（入职既成事实，Offer 后续变更不得倒灌档案锚点）；新建走 draft
 *   （入职单自身审批链不被 Offer 接受 bypass，生效走 B0 OnboardingEffect）。
 * - 过期门（offer.vue expiredByGate）：sent 且 expireDate 已过 → 自动转 expired + 人才沉淀；
 *   accepted 幂等路径的入职新建仍受过期门兜底（talent-effects.ts L73），预填同步/复用不受约束。
 * - deposit：sent→rejected/expired + 人才沉淀（已沉淀同步姓名/tags 追加跟进保留盘点/绩效潜力，
 *   未沉淀新建 source=candidate 并回填 candidate.talentId；talentId 悬空生成新 id 补齐——
 *   R1 Minor-2：逻辑删除主键仍占用，不复用旧 id，与前端演示态差异备案）；
 *   已是目标态幂等短路零写入（需求说明幂等裁决；前端演示态重复沉淀会追加跟进，后端收敛为短路）。
 * - 留痕薪资金段一律 HrMasks.salary（R49 写入侧，台账对 CHANGELOG_VIEW 可见不得入明文）。
 * - 审批预留（Flowable 挂点照 B0 OnboardingEffectServiceImpl）：hr:rec:approve 直接确认路径，
 *   processInstanceId 恒空；审批接入后由回调驱动 accept，本服务不引 Flowable 依赖。
 */
@Service("offerEffectService")
@RequiredArgsConstructor
public class OfferEffectServiceImpl implements OfferEffectService {

    private final HrOfferRepository offerRepository;
    private final HrCandidateRepository candidateRepository;
    private final HrJobPostingRepository jobPostingRepository;
    private final HrRecruitDemandRepository recruitDemandRepository;
    private final HrOnboardingRepository onboardingRepository;
    private final HrTalentRepository talentRepository;
    private final HrTalentFollowRepository talentFollowRepository;
    private final HrChangeLogService changeLogService;

    private static final String FLAG_OFF = "0";
    private static final String EMPTY_JSON_ARRAY = "[]";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String STATUS_DRAFT = "draft";
    private static final String STATUS_PENDING = "pending";
    private static final String STATUS_SENT = "sent";
    private static final String STATUS_ACCEPTED = "accepted";
    private static final String STATUS_REJECTED = "rejected";
    private static final String STATUS_EXPIRED = "expired";
    private static final String DOC_EFFECTED = "effected";
    private static final String TALENT_SOURCE_CANDIDATE = "candidate";
    /** 入职清单种子（talent-effects.ts L89-94 逐字，与 P0 入职种子同口径） */
    private static final String[][] ONBOARDING_CHECKLIST = {
            {"IT 账号开通", "IT"}, {"工位安排", "行政"}, {"门禁办理", "行政"}, {"导师指定", "部门负责人"}
    };
    /** 试用期月数（talent-effects.ts L87 probationMonths: 3） */
    private static final int PROBATION_MONTHS = 3;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AcceptResult accept(Long offerId) {
        HrOffer offer = requireOffer(offerId);
        // 幂等短路（需求说明）：accepted 不再流转状态，仅按 Offer 真源同步入职预填（前端 acceptOffer 同口径）
        if (STATUS_ACCEPTED.equals(offer.getStatus())) {
            HrCandidate candidate = requireCandidate(offer, "候选人不存在，无法生成待入职");
            HrOnboarding onboarding = syncOnboarding(offer, candidate);
            return new AcceptResult("Offer 已接受，复用既有联动", String.valueOf(onboarding.getId()));
        }
        // 状态门（offer.vue OFFER_TRANSITIONS：仅 sent 可接受）
        if (!STATUS_SENT.equals(offer.getStatus())) {
            throw new ServiceException("Offer 状态「" + offer.getStatus() + "」不允许接受");
        }
        HrCandidate candidate = requireCandidate(offer, "候选人不存在，无法流转 Offer");
        // 过期门（offer.vue expiredByGate：过期不可接受，自动转 expired 状态与事实对齐 + 人才沉淀）
        if (offer.getExpireDate() != null && offer.getExpireDate().isBefore(LocalDate.now())) {
            transition(offer, STATUS_EXPIRED);
            depositTalent(offer, candidate, STATUS_EXPIRED);
            return new AcceptResult("Offer 已过有效期，不可接受，已标记过期并沉淀人才库", null);
        }
        // 联动前置数据门（linkagePrecheck：职位需求可解析，避免状态已流转而联动半截失败）
        HrRecruitDemand demand = requireDemand(offer);
        transition(offer, STATUS_ACCEPTED);
        HrOnboarding onboarding = ensureOnboarding(offer, candidate, demand);
        return new AcceptResult("已为 " + candidate.getName() + " 生成待入职记录", String.valueOf(onboarding.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deposit(Long offerId, String reason) {
        if (!STATUS_REJECTED.equals(reason) && !STATUS_EXPIRED.equals(reason)) {
            throw new ServiceException("沉淀口径非法，应为 rejected/expired");
        }
        HrOffer offer = requireOffer(offerId);
        // 幂等短路（需求说明）：已是目标态零写入（人才库是独立资产，不随重复调用刷跟进）
        if (reason.equals(offer.getStatus())) {
            return;
        }
        // 状态门：仅 sent 可拒绝/过期（offer.vue OFFER_TRANSITIONS）；其余状态与沉淀口径不符
        if (!STATUS_SENT.equals(offer.getStatus())) {
            throw new ServiceException("Offer 状态与沉淀口径不符");
        }
        HrCandidate candidate = requireCandidate(offer, "候选人不存在，无法沉淀人才库");
        transition(offer, reason);
        depositTalent(offer, candidate, reason);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void mark(Long offerId, String action) {
        HrOffer offer = requireOffer(offerId);
        String from = offer.getStatus();
        String to;
        if ("submit".equals(action) && STATUS_DRAFT.equals(from)) {
            to = STATUS_PENDING;
        } else if ("approve".equals(action) && STATUS_PENDING.equals(from)) {
            to = STATUS_SENT;
        } else if ("back".equals(action) && STATUS_PENDING.equals(from)) {
            to = STATUS_DRAFT;
        } else if ("submit".equals(action) || "approve".equals(action) || "back".equals(action)) {
            throw new ServiceException("Offer 状态「" + from + "」不允许该操作");
        } else {
            // accept/reject/expire 带联动，必须走专用方法；未知动作一律拒
            throw new ServiceException("Offer 动作非法，应为 submit/approve/back");
        }
        transition(offer, to);
    }

    // ==================== 内部：状态流转/入职投影/人才沉淀 ====================

    /** 状态流转 + 留痕（offer.vue logChange entity=offer field=状态；乐观锁冲突整事务回滚） */
    private void transition(HrOffer offer, String to) {
        String from = offer.getStatus();
        offer.setStatus(to);
        offer.setUpdateBy(HrAudit.userIdStr());
        offer.setUpdateTime(LocalDateTime.now());
        if (offerRepository.updateById(offer) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        HrChangeLogCmd log = new HrChangeLogCmd();
        log.setEntity("offer");
        log.setEntityId(offer.getId());
        log.setEntityName(offerName(offer));
        log.setField("状态");
        log.setBefore(from);
        log.setAfter(to);
        log.setSourceDoc(String.valueOf(offer.getId()));
        changeLogService.append(log);
    }

    /** accepted 幂等路径的入职同步：既有按真源更新预填/effected 复用；缺失则新建（受过期门兜底） */
    private HrOnboarding syncOnboarding(HrOffer offer, HrCandidate candidate) {
        HrOnboarding existing = findOnboarding(candidate.getId());
        if (existing != null && DOC_EFFECTED.equals(existing.getApprovalStatus())) {
            return existing;
        }
        HrRecruitDemand demand = requireDemand(offer);
        if (existing != null) {
            return updatePrefill(offer, candidate, demand, existing);
        }
        // 过期门兜底（talent-effects.ts L71-75）：幂等复用/同步分支不受约束，仅新建受限
        if (offer.getExpireDate() != null && offer.getExpireDate().isBefore(LocalDate.now())) {
            throw new ServiceException("Offer 已过有效期，不可生成待入职");
        }
        return createOnboarding(offer, candidate, demand);
    }

    /** sent→accepted 主路径的入职确保（前置已过状态/候选人/需求/过期门） */
    private HrOnboarding ensureOnboarding(HrOffer offer, HrCandidate candidate, HrRecruitDemand demand) {
        HrOnboarding existing = findOnboarding(candidate.getId());
        if (existing != null && DOC_EFFECTED.equals(existing.getApprovalStatus())) {
            return existing;
        }
        if (existing != null) {
            return updatePrefill(offer, candidate, demand, existing);
        }
        return createOnboarding(offer, candidate, demand);
    }

    /** 幂等键只认 candidateId（双投影口径：OB1 无 candidateId 不命中，保留为历史投影不覆盖不回收） */
    private HrOnboarding findOnboarding(Long candidateId) {
        HrOnboarding condition = new HrOnboarding();
        condition.setCandidateId(candidateId);
        PageResult<HrOnboarding> page = onboardingRepository.selectPage(1, 50, condition);
        List<HrOnboarding> rows = page.getRows();
        if (rows.isEmpty()) {
            return null;
        }
        // 已生效记录优先复用（入职既成事实）；否则取最新一条（仓储 create_time 倒序）
        for (HrOnboarding row : rows) {
            if (DOC_EFFECTED.equals(row.getApprovalStatus())) {
                return row;
            }
        }
        return rows.get(0);
    }

    /** 既有待入职按 Offer 真源更新预填；值未变零写入（防重复 accept 刷留痕，需求说明幂等裁决） */
    private HrOnboarding updatePrefill(HrOffer offer, HrCandidate candidate, HrRecruitDemand demand,
                                       HrOnboarding existing) {
        boolean changed = !Objects.equals(existing.getName(), candidate.getName())
                || !Objects.equals(existing.getPhone(), candidate.getPhone())
                || !Objects.equals(existing.getDeptId(), demand.getDeptId())
                || !Objects.equals(existing.getPostId(), offer.getPostId())
                || !Objects.equals(existing.getLevelId(), offer.getLevelId())
                || !Objects.equals(existing.getPlannedEntryDate(), offer.getEntryDate())
                || !Objects.equals(existing.getSalary(), offer.getSalary());
        if (!changed) {
            return existing;
        }
        String before = onboardingSnapshot(existing);
        existing.setName(candidate.getName());
        existing.setPhone(candidate.getPhone());
        existing.setDeptId(demand.getDeptId());
        existing.setPostId(offer.getPostId());
        existing.setLevelId(offer.getLevelId());
        existing.setPlannedEntryDate(offer.getEntryDate());
        existing.setSalary(offer.getSalary());
        existing.setUpdateBy(HrAudit.userIdStr());
        existing.setUpdateTime(LocalDateTime.now());
        if (onboardingRepository.updateById(existing) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        appendLog("onboarding", existing.getId(), existing.getName(), "Offer联动更新",
                before, onboardingSnapshot(existing), offer.getId());
        return existing;
    }

    /** 新建待入职（draft 态，字段映射照 onboardingPrefill：候选人 name/phone + Offer 真源其余） */
    private HrOnboarding createOnboarding(HrOffer offer, HrCandidate candidate, HrRecruitDemand demand) {
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrOnboarding ob = new HrOnboarding();
        ob.setCandidateId(candidate.getId());
        ob.setName(candidate.getName());
        ob.setPhone(candidate.getPhone());
        ob.setDeptId(demand.getDeptId());
        ob.setPostId(offer.getPostId());
        ob.setLevelId(offer.getLevelId());
        ob.setPlannedEntryDate(offer.getEntryDate());
        ob.setSalary(offer.getSalary());
        ob.setEmployeeNo("");
        ob.setProbationMonths(PROBATION_MONTHS);
        ob.setChecklist(checklistJson());
        ob.setAttachments(EMPTY_JSON_ARRAY);
        ob.setApprovalStatus(STATUS_DRAFT);
        // 审批预留：对接 Flowable 前恒空（DTO 空串↔null 应用层互映射）
        ob.setProcessInstanceId(null);
        ob.setApprovedBy("");
        ob.setApprovalComment("");
        ob.setDelFlag(FLAG_OFF);
        ob.setRevision(0);
        ob.setCreateBy(operator);
        ob.setCreateTime(now);
        ob.setUpdateBy(operator);
        ob.setUpdateTime(now);
        onboardingRepository.insert(ob);
        appendLog("onboarding", ob.getId(), ob.getName(), "Offer接受建档",
                "", onboardingSnapshot(ob), offer.getId());
        appendLog("candidate", candidate.getId(), candidate.getName(), "Offer接受",
                "", "生成待入职 " + ob.getId(), offer.getId());
        return ob;
    }

    /**
     * 人才沉淀（depositOfferTalent 逐字）：已沉淀同步姓名/tags 追加跟进（保留盘点/绩效潜力），
     * 未沉淀新建 source=candidate 并回填 candidate.talentId；talentId 悬空生成新 id 补齐
     * （R1 Minor-2：不复用旧 id，逻辑删除后主键仍占用会同键冲突）。
     * 人才库是独立资产，不随 Offer 删除回收。
     */
    private void depositTalent(HrOffer offer, HrCandidate candidate, String reason) {
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        String text = (STATUS_REJECTED.equals(reason) ? "Offer 拒绝" : "Offer 过期") + "，沉淀人才库";
        HrTalent existing = candidate.getTalentId() == null ? null : talentRepository.selectById(candidate.getTalentId());
        Long talentId;
        if (existing != null) {
            existing.setName(candidate.getName());
            existing.setTags(candidate.getTags());
            existing.setUpdateBy(operator);
            existing.setUpdateTime(now);
            if (talentRepository.updateById(existing) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
            talentId = existing.getId();
        } else {
            HrTalent talent = new HrTalent();
            // R1 Minor-2：悬空 talentId 不复用旧 id——逻辑删除后主键仍占用，同 id insert 必冲突；
            // 直接生成新 id 回填 candidate.talentId（前端演示态 id: candidate.talentId || nextId('TL')
            // 复用同 id 是内存数组语义，落库不成立，差异备案）
            talent.setName(candidate.getName());
            talent.setSource(TALENT_SOURCE_CANDIDATE);
            talent.setUserId(null);
            talent.setTags(candidate.getTags());
            talent.setPerformance("");
            talent.setPotential("");
            talent.setDelFlag(FLAG_OFF);
            talent.setRevision(0);
            talent.setCreateBy(operator);
            talent.setCreateTime(now);
            talent.setUpdateBy(operator);
            talent.setUpdateTime(now);
            talentId = talentRepository.insert(talent);
            candidate.setTalentId(talentId);
            candidate.setUpdateBy(operator);
            candidate.setUpdateTime(now);
            if (candidateRepository.updateById(candidate) == 0) {
                throw new ServiceException(CONFLICT_MSG);
            }
        }
        HrTalentFollow follow = new HrTalentFollow();
        follow.setTalentId(talentId);
        follow.setFollowTime(now);
        follow.setContent(text);
        follow.setFollowBy(HrAudit.nickName());
        follow.setDelFlag(FLAG_OFF);
        follow.setRevision(0);
        follow.setCreateBy(operator);
        follow.setCreateTime(now);
        follow.setUpdateBy(operator);
        follow.setUpdateTime(now);
        talentFollowRepository.insert(follow);
        appendLog("talent", talentId, candidate.getName(),
                STATUS_REJECTED.equals(reason) ? "Offer拒绝沉淀" : "Offer过期沉淀",
                "", candidate.getName() + "/来源=候选人", offer.getId());
    }

    // ==================== 内部：门/投影工具 ====================

    private HrOffer requireOffer(Long offerId) {
        if (offerId == null) {
            throw new ServiceException("Offer id 不能为空");
        }
        HrOffer offer = offerRepository.selectById(offerId);
        if (offer == null) {
            throw new ServiceException("Offer 不存在");
        }
        return offer;
    }

    private HrCandidate requireCandidate(HrOffer offer, String message) {
        HrCandidate candidate = offer.getCandidateId() == null ? null : candidateRepository.selectById(offer.getCandidateId());
        if (candidate == null) {
            throw new ServiceException(message);
        }
        return candidate;
    }

    /** 部门取职位关联需求真源（offer 不持有 deptId，不另建第二份口径，onboardingPrefill 注释） */
    private HrRecruitDemand requireDemand(HrOffer offer) {
        HrJobPosting posting = offer.getPostingId() == null ? null : jobPostingRepository.selectById(offer.getPostingId());
        HrRecruitDemand demand = posting == null ? null : recruitDemandRepository.selectById(posting.getDemandId());
        if (demand == null) {
            throw new ServiceException("Offer 关联职位或需求不存在，无法生成待入职");
        }
        return demand;
    }

    /** 留痕快照（onboardingSnapshot 逐字；薪资 HrMasks 掩码，R49 写入侧） */
    private String onboardingSnapshot(HrOnboarding ob) {
        String date = ob.getPlannedEntryDate() == null ? "" : ob.getPlannedEntryDate().toString();
        return ob.getName() + "/入职" + date + "/薪资" + HrMasks.salary(ob.getSalary());
    }

    /** offer 留痕展示名（候选人姓名投影；候选人缺失兜底 id） */
    private String offerName(HrOffer offer) {
        HrCandidate candidate = offer.getCandidateId() == null ? null : candidateRepository.selectById(offer.getCandidateId());
        return candidate == null ? String.valueOf(offer.getId()) : candidate.getName();
    }

    private String checklistJson() {
        List<Map<String, Object>> items = new ArrayList<>();
        for (String[] row : ONBOARDING_CHECKLIST) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("item", row[0]);
            item.put("done", false);
            item.put("owner", row[1]);
            items.add(item);
        }
        return JsonUtils.toJsonString(items);
    }

    private void appendLog(String entity, Long entityId, String entityName, String field,
                           String before, String after, Long sourceOfferId) {
        HrChangeLogCmd log = new HrChangeLogCmd();
        log.setEntity(entity);
        log.setEntityId(entityId);
        log.setEntityName(entityName);
        log.setField(field);
        log.setBefore(before);
        log.setAfter(after);
        log.setSourceDoc(String.valueOf(sourceOfferId));
        changeLogService.append(log);
    }
}
package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerCertRenewCmd;
import org.flowengine.partner.application.cmd.PartnerLeadConvertCmd;
import org.flowengine.partner.application.cmd.PartnerOppCloseCmd;
import org.flowengine.partner.application.cmd.PartnerOppReviewCmd;
import org.flowengine.partner.application.cmd.PartnerOpportunityCmd;
import org.flowengine.partner.application.cmd.PartnerSolutionCmd;
import org.flowengine.partner.application.cmd.PartnerSolutionReviewCmd;
import org.flowengine.partner.application.service.FePartnerOpportunityService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerEcoCert;
import org.flowengine.partner.domain.entity.FePartnerJointSolution;
import org.flowengine.partner.domain.entity.FePartnerLead;
import org.flowengine.partner.domain.entity.FePartnerMilestone;
import org.flowengine.partner.domain.entity.FePartnerOpportunity;
import org.flowengine.partner.domain.entity.FePartnerWinReview;
import org.flowengine.partner.domain.enums.PartnerEcoCertStatusEnum;
import org.flowengine.partner.domain.enums.PartnerLeadStatusEnum;
import org.flowengine.partner.domain.enums.PartnerOppMilestoneStatusEnum;
import org.flowengine.partner.domain.enums.PartnerOppStageEnum;
import org.flowengine.partner.domain.enums.PartnerSolutionStatusEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import org.flowengine.partner.domain.query.FePartnerLeadQuery;
import org.flowengine.partner.domain.query.FePartnerOpportunityQuery;
import org.flowengine.partner.domain.repository.FePartnerEcoCertRepository;
import org.flowengine.partner.domain.repository.FePartnerJointSolutionRepository;
import org.flowengine.partner.domain.repository.FePartnerLeadRepository;
import org.flowengine.partner.domain.repository.FePartnerMilestoneRepository;
import org.flowengine.partner.domain.repository.FePartnerOpportunityRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerWinReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * 专项商机族应用服务实现（契约 05 卷 §5.2 / 附录 A.100.9，真源 demo/opportunity.ts）。
 *
 * <p>20261116-chenweihua：只注入 Repository 端口（00 卷分层铁律）。六资源一个族服务
 * （Fulfillment/Settlement 先例）：opportunity/lead/jointSolution 为 owner 档自有归属列，
 * milestone/winReview 归属借父商机、ecoCert 归属借父伙伴主档。
 * 业务规则逐条复刻 demo：阶段推进链、关闭必填复盘、线索转化回写、方案分成校验
 * （合计 100% / 伙伴分成上限 50% / 非负 / 金额大于 0）、复核人不得自批自审、
 * 里程碑完成、认证续期必须晚于今天且晚于原值。</p>
 *
 * <p>与 demo 的后端口径差异（均记录 §5.13）：编号前缀+雪花（demo 年份序号仅演示态）；
 * owner 缺省登录昵称（demo 硬编码渠道部·赵磊）；lead/milestone/ecoCert 契约无 create 端点。</p>
 */
@Slf4j
@Service("partnerOpportunityService")
@RequiredArgsConstructor
public class FePartnerOpportunityServiceImpl implements FePartnerOpportunityService {

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String OPP_LABEL = "商机";
    private static final String SOLUTION_LABEL = "联合方案";
    private static final String DEFAULT_SOURCE = "伙伴报备";
    /** 伙伴分成上限（demo SHARE_CAP） */
    private static final BigDecimal SHARE_CAP = new BigDecimal("0.5");
    /** 推进链只含前四阶段，赢单/丢单走关闭动作（demo STAGE_FLOW） */
    private static final List<String> STAGE_FLOW = List.of(
            PartnerOppStageEnum.LEAD.getCode(),
            PartnerOppStageEnum.QUALIFIED.getCode(),
            PartnerOppStageEnum.PROPOSAL.getCode(),
            PartnerOppStageEnum.NEGOTIATION.getCode());
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final FePartnerOpportunityRepository opportunityRepository;
    private final FePartnerLeadRepository leadRepository;
    private final FePartnerJointSolutionRepository solutionRepository;
    private final FePartnerMilestoneRepository milestoneRepository;
    private final FePartnerWinReviewRepository winReviewRepository;
    private final FePartnerEcoCertRepository ecoCertRepository;
    private final FePartnerRepository partnerRepository;

    // ==================== 列表 ====================

    @Override
    public PageResult<FePartnerOpportunity> pageOpportunity(int pageNum, int pageSize, FePartnerOpportunityQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerOpportunityQuery q = query == null ? new FePartnerOpportunityQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return opportunityRepository.selectPage(pn, ps, q);
    }

    @Override
    public PageResult<FePartnerLead> pageLead(int pageNum, int pageSize, FePartnerLeadQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerLeadQuery q = query == null ? new FePartnerLeadQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return leadRepository.selectPage(pn, ps, q);
    }

    // ==================== 商机报备 / 推进 / 关闭 / 补录复盘 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createOpportunity(PartnerOpportunityCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("商机信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请先选择伙伴");
        }
        FePartner partner = partnerRepository.selectById(cmd.getPartnerId());
        if (partner == null) {
            throw new ServiceException("请先选择伙伴");
        }
        PartnerScopeGuard.assertScope(partner);
        if (!PartnerStatusEnum.QUALIFIED.getCode().equals(partner.getStatus())) {
            throw new ServiceException("只有「合格」状态的伙伴可以报备商机（当前主档状态不允许）");
        }
        if (StringUtils.isBlank(cmd.getTitle()) || StringUtils.isBlank(cmd.getCustomerName())) {
            throw new ServiceException("请填写商机名称与客户名称");
        }
        if (StringUtils.isBlank(cmd.getRegion()) || StringUtils.isBlank(cmd.getLine())) {
            throw new ServiceException("请选择区域与产品线");
        }
        if (cmd.getExpectedAmount() == null || cmd.getExpectedAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("预计金额必须大于 0");
        }
        LocalDate closeAt = requireFutureDate(cmd.getExpectedCloseAt(), "预计关闭日期");

        FePartnerOpportunity entity = new FePartnerOpportunity();
        entity.setOppNo("OPP" + SnowflakeIdUtils.nextIdStr());
        entity.setTitle(cmd.getTitle().trim());
        entity.setPartnerId(cmd.getPartnerId());
        entity.setCustomerName(cmd.getCustomerName().trim());
        entity.setRegion(cmd.getRegion().trim());
        entity.setLine(cmd.getLine().trim());
        entity.setExpectedAmount(cmd.getExpectedAmount());
        entity.setStage(PartnerOppStageEnum.LEAD.getCode());
        entity.setSource(StringUtils.isBlank(cmd.getSource()) ? DEFAULT_SOURCE : cmd.getSource().trim());
        entity.setOwner(StringUtils.isBlank(cmd.getOwner()) ? nullToEmpty(PartnerAudit.nickName()) : cmd.getOwner().trim());
        entity.setCreatedAt(LocalDate.now().toString());
        entity.setExpectedCloseAt(closeAt.toString());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return opportunityRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void advanceOpportunity(Long id) {
        FePartnerOpportunity opp = requireOpp(id);
        if (!isActive(opp)) {
            throw new ServiceException("已关闭的商机不能推进");
        }
        int idx = STAGE_FLOW.indexOf(opp.getStage());
        if (idx < 0 || idx >= STAGE_FLOW.size() - 1) {
            throw new ServiceException("商务中之后请走「赢单/丢单」关闭并填写复盘");
        }
        opp.setStage(STAGE_FLOW.get(idx + 1));
        stampUpdate(opp);
        if (opportunityRepository.update(opp) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeOpportunity(PartnerOppCloseCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("商机 id 不能为空");
        }
        FePartnerOpportunity opp = requireOpp(cmd.getId());
        if (!isActive(opp)) {
            throw new ServiceException("只有进行中的商机可以关闭");
        }
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写赢单/丢单原因，复盘要能追溯");
        }
        if (StringUtils.isBlank(cmd.getLessons())) {
            throw new ServiceException("请填写经验教训，复盘不是走形式");
        }
        if (StringUtils.isBlank(cmd.getReviewer())) {
            throw new ServiceException("请填写复盘人");
        }
        String result = cmd.getResult();
        if (!PartnerOppStageEnum.WON.getCode().equals(result) && !PartnerOppStageEnum.LOST.getCode().equals(result)) {
            throw new ServiceException("关闭结果不正确，应为 won/lost");
        }
        opp.setStage(result);
        opp.setCloseNote(cmd.getReason().trim());
        stampUpdate(opp);
        if (opportunityRepository.update(opp) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        insertWinReview(opp, result, cmd.getReason(), cmd.getLessons(), cmd.getReviewer());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void backfillReview(PartnerOppReviewCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("商机 id 不能为空");
        }
        FePartnerOpportunity opp = requireOpp(cmd.getId());
        if (isActive(opp)) {
            throw new ServiceException("只有已关闭的商机可以补录复盘");
        }
        if (winReviewRepository.selectByOppId(opp.getId()) != null) {
            throw new ServiceException("该商机已有复盘，无需补录");
        }
        if (StringUtils.isBlank(cmd.getReason()) || StringUtils.isBlank(cmd.getLessons())
                || StringUtils.isBlank(cmd.getReviewer())) {
            throw new ServiceException("补录复盘必须填写原因、经验教训与复盘人");
        }
        insertWinReview(opp, opp.getStage(), cmd.getReason(), cmd.getLessons(), cmd.getReviewer());
    }

    // ==================== 线索转化 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long convertLead(PartnerLeadConvertCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("线索 id 不能为空");
        }
        FePartnerLead lead = leadRepository.selectById(cmd.getId());
        if (lead == null) {
            throw new ServiceException("只有新建/跟进中的线索可以转化");
        }
        PartnerDocScopeGuard.assertScope(lead.getId(), lead.getOwnerId(), lead.getDeptId(), "线索");
        if (PartnerLeadStatusEnum.CONVERTED.getCode().equals(lead.getStatus())
                || PartnerLeadStatusEnum.INVALID.getCode().equals(lead.getStatus())) {
            throw new ServiceException("只有新建/跟进中的线索可以转化");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请选择「合格」状态的伙伴承接该线索");
        }
        FePartner partner = partnerRepository.selectById(cmd.getPartnerId());
        if (partner == null) {
            throw new ServiceException("请选择「合格」状态的伙伴承接该线索");
        }
        PartnerScopeGuard.assertScope(partner);
        if (!PartnerStatusEnum.QUALIFIED.getCode().equals(partner.getStatus())) {
            throw new ServiceException("请选择「合格」状态的伙伴承接该线索");
        }
        if (cmd.getExpectedAmount() == null || cmd.getExpectedAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("预计金额必须大于 0");
        }
        LocalDate closeAt = requireFutureDate(cmd.getExpectedCloseAt(), "预计关闭日期");

        FePartnerOpportunity opp = new FePartnerOpportunity();
        opp.setOppNo("OPP" + SnowflakeIdUtils.nextIdStr());
        opp.setTitle(lead.getCompany() + " " + lead.getIntentLine() + "商机");
        opp.setPartnerId(cmd.getPartnerId());
        opp.setCustomerName(lead.getCompany());
        opp.setRegion(lead.getRegion());
        opp.setLine(lead.getIntentLine());
        opp.setExpectedAmount(cmd.getExpectedAmount());
        opp.setStage(PartnerOppStageEnum.QUALIFIED.getCode());
        opp.setSource(mapLeadSource(lead.getSource()));
        opp.setOwner(nullToEmpty(PartnerAudit.nickName()));
        opp.setCreatedAt(LocalDate.now().toString());
        opp.setExpectedCloseAt(closeAt.toString());
        opp.setVersion(1);
        fillOwnerFromLogin(opp);
        stampCreate(opp);
        Long newOppId = opportunityRepository.insert(opp);

        lead.setStatus(PartnerLeadStatusEnum.CONVERTED.getCode());
        lead.setConvertedOppId(newOppId);
        stampUpdate(lead);
        if (leadRepository.update(lead) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return newOppId;
    }

    // ==================== 联合方案 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createSolution(PartnerSolutionCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("联合方案信息不能为空");
        }
        if (cmd.getOppId() == null) {
            throw new ServiceException("请先选择商机");
        }
        FePartnerOpportunity opp = opportunityRepository.selectById(cmd.getOppId());
        if (opp == null) {
            throw new ServiceException("请先选择商机");
        }
        PartnerDocScopeGuard.assertScope(opp.getId(), opp.getOwnerId(), opp.getDeptId(), OPP_LABEL);
        if (!isActive(opp)) {
            throw new ServiceException("已关闭的商机不能再建联合方案");
        }
        if (StringUtils.isBlank(cmd.getTitle())) {
            throw new ServiceException("请填写方案名称");
        }
        BigDecimal ourShare = nvl(cmd.getOurShare());
        BigDecimal partnerShare = nvl(cmd.getPartnerShare());
        BigDecimal amount = nvl(cmd.getAmount());
        List<String> issues = checkSolution(ourShare, partnerShare, amount);
        if (!issues.isEmpty()) {
            throw new ServiceException("方案被拦截：" + String.join("；", issues));
        }
        if (StringUtils.isBlank(cmd.getSubmittedBy())) {
            throw new ServiceException("请填写提交人");
        }
        FePartnerJointSolution entity = new FePartnerJointSolution();
        entity.setSolNo("SOL" + SnowflakeIdUtils.nextIdStr());
        entity.setTitle(cmd.getTitle().trim());
        entity.setOppId(opp.getId());
        entity.setPartnerId(opp.getPartnerId());
        entity.setStatus(PartnerSolutionStatusEnum.REVIEWING.getCode());
        entity.setOurShare(ourShare);
        entity.setPartnerShare(partnerShare);
        entity.setAmount(amount);
        entity.setSubmittedBy(cmd.getSubmittedBy().trim());
        entity.setCreatedAt(LocalDate.now().toString());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return solutionRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitSolution(Long id) {
        FePartnerJointSolution solution = requireSolution(id);
        if (!PartnerSolutionStatusEnum.DRAFT.getCode().equals(solution.getStatus())) {
            throw new ServiceException("只有草稿状态的方案可以提交审批");
        }
        List<String> issues = checkSolution(nvl(solution.getOurShare()), nvl(solution.getPartnerShare()), solution.getAmount());
        if (!issues.isEmpty()) {
            throw new ServiceException("提交被拦截：" + String.join("；", issues));
        }
        solution.setStatus(PartnerSolutionStatusEnum.REVIEWING.getCode());
        stampUpdate(solution);
        if (solutionRepository.update(solution) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reviewSolution(PartnerSolutionReviewCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("联合方案 id 不能为空");
        }
        FePartnerJointSolution solution = requireSolution(cmd.getId());
        if (!PartnerSolutionStatusEnum.REVIEWING.getCode().equals(solution.getStatus())) {
            throw new ServiceException("只有待审批的方案可以审批");
        }
        if (StringUtils.isBlank(cmd.getReviewer())) {
            throw new ServiceException("请填写复核人");
        }
        if (cmd.getReviewer().trim().equals(solution.getSubmittedBy())) {
            throw new ServiceException("复核人不得与提交人相同，防止自批自审");
        }
        if (StringUtils.isBlank(cmd.getNote())) {
            throw new ServiceException("请填写审批意见");
        }
        boolean approve = Boolean.TRUE.equals(cmd.getApprove());
        if (approve) {
            List<String> issues = checkSolution(nvl(solution.getOurShare()), nvl(solution.getPartnerShare()), solution.getAmount());
            if (!issues.isEmpty()) {
                throw new ServiceException("不能通过：" + String.join("；", issues));
            }
        }
        solution.setStatus(approve ? PartnerSolutionStatusEnum.APPROVED.getCode() : PartnerSolutionStatusEnum.REJECTED.getCode());
        solution.setReviewedBy(cmd.getReviewer().trim());
        solution.setReviewNote(cmd.getNote().trim());
        stampUpdate(solution);
        if (solutionRepository.update(solution) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 里程碑 / 生态认证 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeMilestone(Long id) {
        if (id == null) {
            throw new ServiceException("里程碑 id 不能为空");
        }
        FePartnerMilestone milestone = milestoneRepository.selectById(id);
        if (milestone == null || PartnerOppMilestoneStatusEnum.DONE.getCode().equals(milestone.getStatus())) {
            throw new ServiceException("该里程碑已完成或不存在");
        }
        FePartnerOpportunity opp = opportunityRepository.selectById(milestone.getOppId());
        if (opp == null) {
            throw new ServiceException("商机不存在或已删除");
        }
        PartnerDocScopeGuard.assertScope(opp.getId(), opp.getOwnerId(), opp.getDeptId(), OPP_LABEL);
        milestone.setStatus(PartnerOppMilestoneStatusEnum.DONE.getCode());
        milestone.setDoneAt(LocalDate.now().toString());
        stampUpdate(milestone);
        if (milestoneRepository.update(milestone) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void renewCert(PartnerCertRenewCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("认证 id 不能为空");
        }
        FePartnerEcoCert cert = ecoCertRepository.selectById(cmd.getId());
        if (cert == null) {
            throw new ServiceException("认证不存在");
        }
        FePartner partner = partnerRepository.selectById(cert.getPartnerId());
        PartnerScopeGuard.assertScope(partner);
        String newValidTo = firstNonBlank(cmd.getValidTo(), cmd.getNewValidTo());
        LocalDate newDate = requireFutureDate(newValidTo, "新有效期");
        if (cert.getValidTo() != null && !newDate.isAfter(LocalDate.parse(cert.getValidTo()))) {
            throw new ServiceException("新有效期必须晚于原有效期，续期不是改期");
        }
        cert.setValidTo(newDate.toString());
        cert.setStatus(PartnerEcoCertStatusEnum.ACTIVE.getCode());
        stampUpdate(cert);
        if (ecoCertRepository.update(cert) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 私有辅助 ====================

    private FePartnerOpportunity requireOpp(Long id) {
        if (id == null) {
            throw new ServiceException("商机 id 不能为空");
        }
        FePartnerOpportunity opp = opportunityRepository.selectById(id);
        if (opp == null) {
            throw new ServiceException("商机不存在或已删除");
        }
        PartnerDocScopeGuard.assertScope(opp.getId(), opp.getOwnerId(), opp.getDeptId(), OPP_LABEL);
        return opp;
    }

    private FePartnerJointSolution requireSolution(Long id) {
        if (id == null) {
            throw new ServiceException("联合方案 id 不能为空");
        }
        FePartnerJointSolution solution = solutionRepository.selectById(id);
        if (solution == null) {
            throw new ServiceException("联合方案不存在或已删除");
        }
        PartnerDocScopeGuard.assertScope(solution.getId(), solution.getOwnerId(), solution.getDeptId(), SOLUTION_LABEL);
        return solution;
    }

    /** 进行中 = 未赢单未丢单 */
    private boolean isActive(FePartnerOpportunity opp) {
        return !PartnerOppStageEnum.WON.getCode().equals(opp.getStage())
                && !PartnerOppStageEnum.LOST.getCode().equals(opp.getStage());
    }

    /**
     * 方案分成校验（demo checkSolution 单一口径，create/submit/review 共用）。
     * 顺序：合计 100% → 伙伴分成上限 50% → 非负 → 金额大于 0；null 分成按 0 处理。
     */
    private List<String> checkSolution(BigDecimal ourShare, BigDecimal partnerShare, BigDecimal amount) {
        List<String> issues = new ArrayList<>();
        BigDecimal sum = ourShare.add(partnerShare).setScale(4, RoundingMode.HALF_UP);
        if (sum.compareTo(BigDecimal.ONE) != 0) {
            issues.add("双方分成合计必须为 100%（当前 " + percent(sum) + "%）");
        }
        if (partnerShare.compareTo(SHARE_CAP) > 0) {
            issues.add("伙伴分成 " + percent(partnerShare) + "% 超过上限 50%");
        }
        if (ourShare.compareTo(BigDecimal.ZERO) < 0 || partnerShare.compareTo(BigDecimal.ZERO) < 0) {
            issues.add("分成不能为负");
        }
        if (amount != null && amount.compareTo(BigDecimal.ZERO) <= 0) {
            issues.add("方案金额必须大于 0");
        }
        return issues;
    }

    /** 0–1 比率 → 百分比整数文案（demo 同口径：*100 后 HALF_UP 取整） */
    private String percent(BigDecimal ratio) {
        return ratio.multiply(new BigDecimal("100")).setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    /** 关闭/补录共用：生成复盘归档（金额取商机预计金额快照） */
    private void insertWinReview(FePartnerOpportunity opp, String result, String reason, String lessons, String reviewer) {
        FePartnerWinReview review = new FePartnerWinReview();
        review.setOppId(opp.getId());
        review.setResult(result);
        review.setAmount(opp.getExpectedAmount());
        review.setReason(reason.trim());
        review.setLessons(lessons.trim());
        review.setReviewer(reviewer.trim());
        review.setCreatedAt(LocalDate.now().toString());
        review.setVersion(1);
        stampCreate(review);
        winReviewRepository.insert(review);
    }

    /** 线索来源映射（demo convertLead）：市场活动/官网注册 → 自拓，其余保留 */
    private String mapLeadSource(String source) {
        if ("市场活动".equals(source) || "官网注册".equals(source)) {
            return "自拓";
        }
        return StringUtils.isBlank(source) ? DEFAULT_SOURCE : source;
    }

    /** 必填未来日期：空或 ≤今天 → 「{label}必须晚于今天」；格式错 → 「{label}格式不正确，应为 yyyy-MM-dd」 */
    private LocalDate requireFutureDate(String value, String label) {
        if (StringUtils.isBlank(value)) {
            throw new ServiceException(label + "必须晚于今天");
        }
        LocalDate date = parseDate(value, label);
        if (!date.isAfter(LocalDate.now())) {
            throw new ServiceException(label + "必须晚于今天");
        }
        return date;
    }

    private LocalDate parseDate(String value, String label) {
        try {
            return LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd");
        }
    }

    private String firstNonBlank(String first, String second) {
        if (StringUtils.isNotBlank(first)) {
            return first.trim();
        }
        return StringUtils.isNotBlank(second) ? second.trim() : null;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private int normalizePageNum(int pageNum) {
        return pageNum < 1 ? 1 : pageNum;
    }

    private int normalizePageSize(int pageSize) {
        int size = pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private void fillOwnerFromLogin(FePartnerOpportunity e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void fillOwnerFromLogin(FePartnerJointSolution e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerOpportunity e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerJointSolution e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerWinReview e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerOpportunity e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerLead e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerJointSolution e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerMilestone e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerEcoCert e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}
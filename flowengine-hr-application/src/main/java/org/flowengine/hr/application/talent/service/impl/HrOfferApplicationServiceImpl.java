package org.flowengine.hr.application.talent.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.application.talent.cmd.HrOfferCmd;
import org.flowengine.hr.application.talent.query.HrOfferQuery;
import org.flowengine.hr.application.talent.service.HrOfferApplicationService;
import org.flowengine.hr.application.talent.vo.HrOfferVo;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.repository.HrJobLevelRepository;
import org.flowengine.hr.domain.talent.entity.HrJobPosting;
import org.flowengine.hr.domain.talent.entity.HrOffer;
import org.flowengine.hr.domain.talent.entity.HrRecruitDemand;
import org.flowengine.hr.domain.talent.repository.HrCandidateRepository;
import org.flowengine.hr.domain.talent.repository.HrJobPostingRepository;
import org.flowengine.hr.domain.talent.repository.HrOfferRepository;
import org.flowengine.hr.domain.talent.repository.HrRecruitDemandRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 录用 Offer 应用服务实现。
 * 20261117-chenweihua：字段门照 offer.vue offerFieldsError/resolveOffer（候选人/职位/职级存在、
 * 入职日/有效期正则+历法双门、有效期不得晚于入职日——接受须先于入职）；薪资门照 resolveSalary
 * （非负有效数字，null 先拦防 Number(null)=0 伪装合法）；postId 服务端由职位关联需求推导
 * （resolveOffer postId=demand.postId，防客户端臆造）。
 *
 * <p>create 置 draft；通用 update/remove 仅 draft 可改/可删（「仅草稿状态可编辑」+ 头注释
 * 「仅草稿可编辑/可删除」）；送审/发出/接受/拒绝/过期动作、accepted 入职双投影（OFR4）、
 * 过期门（OFR6）均归 T5 OfferEffectService 专用端点。
 * 20261117-chenweihua B3-T5 薪资字段级掩码（R49）：list/detail 出参经 HrOfferVo 拷贝掩码
 * （无 SALARY_VIEW → salary null，禁改原实体）；create/update 携带薪资且无 SALARY_VIEW 拒。
 * 留痕裁决（B1/B2 红线一致）：通用 CRUD 无副作用——不自动写 changeLog/联动（留痕归 T5 专用端点）。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrOfferApplicationService")
@RequiredArgsConstructor
public class HrOfferApplicationServiceImpl implements HrOfferApplicationService {

    private final HrOfferRepository offerRepository;
    private final HrCandidateRepository candidateRepository;
    private final HrJobPostingRepository jobPostingRepository;
    private final HrRecruitDemandRepository recruitDemandRepository;
    private final HrJobLevelRepository jobLevelRepository;
    private final HrPermissionGate permissionGate;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "Offer 不存在或已删除";
    private static final String STATUS_DRAFT = "draft";
    private static final String SALARY_DENIED = "无薪资查看权限，不可编辑薪资";

    @Override
    public PageResult<HrOfferVo> page(int pageNum, int pageSize, HrOfferQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrOffer condition = new HrOffer();
        if (query != null) {
            condition.setCandidateId(query.getCandidateId());
            condition.setPostingId(query.getPostingId());
            condition.setPostId(query.getPostId());
            condition.setLevelId(query.getLevelId());
            condition.setStatus(query.getStatus());
        }
        PageResult<HrOffer> result = offerRepository.selectPage(num, size, condition);
        boolean canSalary = permissionGate.has(HrPermissionGate.SALARY_VIEW);
        List<HrOfferVo> rows = result.getRows().stream().map(e -> HrOfferVo.from(e, canSalary)).toList();
        return PageResult.of(rows, result.getTotal(), result.getPageNum(), result.getPageSize());
    }

    @Override
    public HrOfferVo detail(Long id) {
        return HrOfferVo.from(requireExists(id), permissionGate.has(HrPermissionGate.SALARY_VIEW));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrOfferCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("Offer 信息不能为空");
        }
        requireCandidate(cmd.getCandidateId());
        Long postId = requirePostingAndDerivePost(cmd.getPostingId());
        requireLevel(cmd.getLevelId());
        LocalDate entryDate = requireDate(cmd.getEntryDate(), "入职日须为有效日期");
        LocalDate expireDate = requireDate(cmd.getExpireDate(), "有效期须为有效日期");
        requireExpireNotAfterEntry(expireDate, entryDate);
        requireSalaryEditable(cmd.getSalary());
        requireSalary(cmd.getSalary());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrOffer entity = new HrOffer();
        entity.setCandidateId(cmd.getCandidateId());
        entity.setPostingId(cmd.getPostingId());
        entity.setPostId(postId);
        entity.setLevelId(cmd.getLevelId());
        entity.setSalary(cmd.getSalary());
        entity.setEntryDate(entryDate);
        entity.setExpireDate(expireDate);
        entity.setStatus(STATUS_DRAFT);
        // 审批预留：对接 Flowable 前恒空（DTO 空串↔null 应用层互映射）
        entity.setProcessInstanceId(null);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：薪资金段留痕掩码归 T5 专用端点
        return offerRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrOfferCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("Offer id 不能为空");
        }
        HrOffer exist = requireExists(cmd.getId());
        // 状态门（offer.vue resolveOffer）：仅草稿可编辑，发出后冻结防改坏接受/入职依据
        if (!STATUS_DRAFT.equals(exist.getStatus())) {
            throw new ServiceException("仅草稿状态可编辑");
        }
        // 先读后改：合并入参与现值后重校字段/薪资门；不碰 status/processInstanceId
        Long candidateId = cmd.getCandidateId() != null ? cmd.getCandidateId() : exist.getCandidateId();
        Long postingId = cmd.getPostingId() != null ? cmd.getPostingId() : exist.getPostingId();
        Long levelId = cmd.getLevelId() != null ? cmd.getLevelId() : exist.getLevelId();
        BigDecimal salary = cmd.getSalary() != null ? cmd.getSalary() : exist.getSalary();
        LocalDate entryDate = cmd.getEntryDate() != null
                ? requireDate(cmd.getEntryDate(), "入职日须为有效日期") : exist.getEntryDate();
        LocalDate expireDate = cmd.getExpireDate() != null
                ? requireDate(cmd.getExpireDate(), "有效期须为有效日期") : exist.getExpireDate();
        requireCandidate(candidateId);
        Long postId = requirePostingAndDerivePost(postingId);
        requireLevel(levelId);
        requireExpireNotAfterEntry(expireDate, entryDate);
        // 入参携带薪资才判编辑权（不带薪资沿用现值，无需 SALARY_VIEW）
        requireSalaryEditable(cmd.getSalary());
        requireSalary(salary);
        exist.setCandidateId(candidateId);
        exist.setPostingId(postingId);
        // postId 随职位关联需求重推导（真源推导不接受入参）
        exist.setPostId(postId);
        exist.setLevelId(levelId);
        exist.setSalary(salary);
        exist.setEntryDate(entryDate);
        exist.setExpireDate(expireDate);
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (offerRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的 Offer");
        }
        // 状态门（offer.vue 头注释「仅草稿可编辑/可删除」）：任一越权即整批拒绝（同一事务零写入）
        for (Long id : ids) {
            HrOffer exist = requireExists(id);
            if (!STATUS_DRAFT.equals(exist.getStatus())) {
                throw new ServiceException("仅草稿状态可删除");
            }
        }
        offerRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrOffer requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("Offer id 不能为空");
        }
        HrOffer exist = offerRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void requireCandidate(Long candidateId) {
        if (candidateId == null || candidateRepository.selectById(candidateId) == null) {
            throw new ServiceException("候选人不存在");
        }
    }

    /** 职位存在门 + postId 推导（resolveOffer：职位关联需求不存在即拒，postId=demand.postId） */
    private Long requirePostingAndDerivePost(Long postingId) {
        HrJobPosting posting = postingId == null ? null : jobPostingRepository.selectById(postingId);
        if (posting == null) {
            throw new ServiceException("职位不存在");
        }
        HrRecruitDemand demand = recruitDemandRepository.selectById(posting.getDemandId());
        if (demand == null) {
            throw new ServiceException("职位关联需求不存在");
        }
        return demand.getPostId();
    }

    private void requireLevel(Long levelId) {
        if (levelId == null || jobLevelRepository.selectById(levelId) == null) {
            throw new ServiceException("职级不存在");
        }
    }

    /** 日历日门（offer.vue validDate 正则+历法双门，照 B2 requireEffectDate 先例） */
    private LocalDate requireDate(String raw, String message) {
        if (StringUtils.isBlank(raw) || !raw.trim().matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw new ServiceException(message);
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new ServiceException(message);
        }
    }

    /** 有效期不得晚于入职日（offerFieldsError：接受须先于入职；字符串比较改 LocalDate 比较等价） */
    private void requireExpireNotAfterEntry(LocalDate expireDate, LocalDate entryDate) {
        if (expireDate == null || entryDate == null || expireDate.isAfter(entryDate)) {
            throw new ServiceException("有效期不得晚于入职日");
        }
    }

    /** 薪资门（resolveSalary：非负有效数字，null 先拦）；落职位区间校验归 T5 接受动作（前端保存门无此校验） */
    private void requireSalary(BigDecimal salary) {
        if (salary == null || salary.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("薪资须为非负有效数字");
        }
    }

    /**
     * 薪资编辑权门（R49，B3-T5）：入参携带薪资（非 null）且无 SALARY_VIEW → 拒。
     * 不带薪资（null）沿用现值/由 requireSalary 另行拦截，不触编辑权判定。
     */
    private void requireSalaryEditable(BigDecimal salary) {
        if (salary != null && !permissionGate.has(HrPermissionGate.SALARY_VIEW)) {
            throw new ServiceException(SALARY_DENIED);
        }
    }
}

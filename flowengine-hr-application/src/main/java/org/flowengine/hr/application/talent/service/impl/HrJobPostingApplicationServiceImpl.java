package org.flowengine.hr.application.talent.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.application.talent.cmd.HrJobPostingCmd;
import org.flowengine.hr.application.talent.query.HrJobPostingQuery;
import org.flowengine.hr.application.talent.service.HrJobPostingApplicationService;
import org.flowengine.hr.application.talent.vo.HrJobPostingVo;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrInterview;
import org.flowengine.hr.domain.talent.entity.HrJobPosting;
import org.flowengine.hr.domain.talent.entity.HrOffer;
import org.flowengine.hr.domain.talent.repository.HrInterviewRepository;
import org.flowengine.hr.domain.talent.repository.HrJobPostingRepository;
import org.flowengine.hr.domain.talent.repository.HrOfferRepository;
import org.flowengine.hr.domain.talent.repository.HrRecruitDemandRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 职位发布应用服务实现。
 * 20261117-chenweihua：薪资门照 posting.vue salaryError（非负有效数字+下限≤上限，null 先拦防伪装 0）；
 * create 置 open；通用 update 已关闭职位不可编辑（resolvePosting「已关闭职位不可编辑」），
 * pause/close 状态动作归 T5；remove 被面试或 Offer 引用禁删（removePosting 同口径）。
 *
 * <p>薪资掩码（R49，B3-T5）：list/detail 出参经 HrJobPostingVo 拷贝掩码（无 SALARY_VIEW →
 * salaryMin/salaryMax null，禁改原实体）；create/update 携带薪资区间且无 SALARY_VIEW 拒。
 * 留痕裁决（B1/B2 红线一致）：通用 CRUD 无副作用——不自动写 changeLog/联动。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrJobPostingApplicationService")
@RequiredArgsConstructor
public class HrJobPostingApplicationServiceImpl implements HrJobPostingApplicationService {

    private final HrJobPostingRepository jobPostingRepository;
    private final HrRecruitDemandRepository recruitDemandRepository;
    private final HrInterviewRepository interviewRepository;
    private final HrOfferRepository offerRepository;
    private final HrPermissionGate permissionGate;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "职位不存在或已删除";
    private static final String STATUS_OPEN = "open";
    private static final String STATUS_CLOSED = "closed";
    private static final String SALARY_DENIED = "无薪资查看权限，不可编辑薪资";

    @Override
    public PageResult<HrJobPostingVo> page(int pageNum, int pageSize, HrJobPostingQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrJobPosting condition = new HrJobPosting();
        if (query != null) {
            condition.setDemandId(query.getDemandId());
            condition.setTitle(query.getTitle());
            condition.setLocation(query.getLocation());
            condition.setChannel(query.getChannel());
            condition.setStatus(query.getStatus());
        }
        PageResult<HrJobPosting> result = jobPostingRepository.selectPage(num, size, condition);
        boolean canSalary = permissionGate.has(HrPermissionGate.SALARY_VIEW);
        List<HrJobPostingVo> rows = result.getRows().stream().map(e -> HrJobPostingVo.from(e, canSalary)).toList();
        return PageResult.of(rows, result.getTotal(), result.getPageNum(), result.getPageSize());
    }

    @Override
    public HrJobPostingVo detail(Long id) {
        return HrJobPostingVo.from(requireExists(id), permissionGate.has(HrPermissionGate.SALARY_VIEW));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrJobPostingCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("职位信息不能为空");
        }
        requireDemand(cmd.getDemandId());
        if (StringUtils.isBlank(cmd.getTitle())) {
            throw new ServiceException("职位名称必填");
        }
        requireSalaryEditable(cmd.getSalaryMin(), cmd.getSalaryMax());
        validateSalary(cmd.getSalaryMin(), cmd.getSalaryMax());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrJobPosting entity = new HrJobPosting();
        entity.setDemandId(cmd.getDemandId());
        entity.setTitle(cmd.getTitle().trim());
        entity.setJd(cmd.getJd() == null ? "" : cmd.getJd().trim());
        entity.setRequirements(cmd.getRequirements() == null ? "" : cmd.getRequirements().trim());
        entity.setSalaryMin(cmd.getSalaryMin());
        entity.setSalaryMax(cmd.getSalaryMax());
        entity.setLocation(cmd.getLocation() == null ? "" : cmd.getLocation().trim());
        entity.setChannel(cmd.getChannel() == null ? "" : cmd.getChannel());
        entity.setStatus(STATUS_OPEN);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：留痕掩码归 T5 专用端点
        return jobPostingRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrJobPostingCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("职位 id 不能为空");
        }
        HrJobPosting exist = requireExists(cmd.getId());
        // 状态门（posting.vue resolvePosting）：已关闭职位不可编辑（open/paused 可改，pause/close 动作归 T5）
        if (STATUS_CLOSED.equals(exist.getStatus())) {
            throw new ServiceException("已关闭职位不可编辑");
        }
        // 先读后改：合并入参与现值后重校薪资门；不碰 status（状态动作归 T5）
        if (cmd.getDemandId() != null) {
            requireDemand(cmd.getDemandId());
            exist.setDemandId(cmd.getDemandId());
        }
        if (cmd.getTitle() != null) {
            if (StringUtils.isBlank(cmd.getTitle())) {
                throw new ServiceException("职位名称必填");
            }
            exist.setTitle(cmd.getTitle().trim());
        }
        // 入参携带薪资区间才判编辑权（不带沿用现值，无需 SALARY_VIEW；posting.vue 编辑态掩码闭合）
        requireSalaryEditable(cmd.getSalaryMin(), cmd.getSalaryMax());
        BigDecimal min = cmd.getSalaryMin() != null ? cmd.getSalaryMin() : exist.getSalaryMin();
        BigDecimal max = cmd.getSalaryMax() != null ? cmd.getSalaryMax() : exist.getSalaryMax();
        validateSalary(min, max);
        exist.setSalaryMin(min);
        exist.setSalaryMax(max);
        if (cmd.getJd() != null) {
            exist.setJd(cmd.getJd().trim());
        }
        if (cmd.getRequirements() != null) {
            exist.setRequirements(cmd.getRequirements().trim());
        }
        if (cmd.getLocation() != null) {
            exist.setLocation(cmd.getLocation().trim());
        }
        if (cmd.getChannel() != null) {
            exist.setChannel(cmd.getChannel());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (jobPostingRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的职位");
        }
        // 引用禁删先于删（posting.vue removePosting）：被面试或 Offer 引用即整批拒绝（同一事务零写入）
        for (Long id : ids) {
            HrJobPosting exist = requireExists(id);
            if (referenced(exist.getId())) {
                throw new ServiceException("职位「" + exist.getTitle() + "」被面试或 Offer 引用，禁止删除");
            }
        }
        jobPostingRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrJobPosting requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("职位 id 不能为空");
        }
        HrJobPosting exist = jobPostingRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 关联需求存在门（resolvePosting「关联需求不存在」） */
    private void requireDemand(Long demandId) {
        if (demandId == null || recruitDemandRepository.selectById(demandId) == null) {
            throw new ServiceException("关联需求不存在");
        }
    }

    /** 薪资门（posting.vue salaryError L160-165：null 先拦，非负+下限≤上限） */
    private void validateSalary(BigDecimal min, BigDecimal max) {
        if (min == null || max == null || min.compareTo(BigDecimal.ZERO) < 0 || max.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("薪资须为非负有效数字");
        }
        if (min.compareTo(max) > 0) {
            throw new ServiceException("薪资下限不得高于上限");
        }
    }

    /**
     * 薪资编辑权门（R49，B3-T5）：入参携带薪资区间（任一非 null）且无 SALARY_VIEW → 拒。
     * 不带薪资沿用现值，不触编辑权判定（posting.vue resolveSalary 无 SALARY_VIEW 返回现值同口径）。
     */
    private void requireSalaryEditable(BigDecimal min, BigDecimal max) {
        if ((min != null || max != null) && !permissionGate.has(HrPermissionGate.SALARY_VIEW)) {
            throw new ServiceException(SALARY_DENIED);
        }
    }

    /** 面试/Offer 引用判定（selectPage 精确条件取 total，仓储永远带 del_flag='0'） */
    private boolean referenced(Long postingId) {
        HrInterview ivCond = new HrInterview();
        ivCond.setPostingId(postingId);
        if (interviewRepository.selectPage(1, 1, ivCond).getTotal() > 0) {
            return true;
        }
        HrOffer offerCond = new HrOffer();
        offerCond.setPostingId(postingId);
        return offerRepository.selectPage(1, 1, offerCond).getTotal() > 0;
    }
}

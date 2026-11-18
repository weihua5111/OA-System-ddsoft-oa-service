package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrOnboardingCmd;
import org.flowengine.hr.application.core.query.HrOnboardingQuery;
import org.flowengine.hr.application.core.service.HrOnboardingApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import org.flowengine.hr.domain.core.repository.HrOnboardingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 入职单应用服务实现。
 * 20261117-chenweihua：checklist/attachments JSON 整块 String 透传；单据审批字段服务端维护（创建置 draft）；
 * candidateId 归属不可迁移；生效联动（建账号/回填工号/唯一性收敛）属 T6。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrOnboardingApplicationService")
@RequiredArgsConstructor
public class HrOnboardingApplicationServiceImpl implements HrOnboardingApplicationService {

    private final HrOnboardingRepository onboardingRepository;

    private static final String FLAG_OFF = "0";
    private static final String DOC_DRAFT = "draft";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "入职单不存在或已删除";

    @Override
    public PageResult<HrOnboarding> page(int pageNum, int pageSize, HrOnboardingQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrOnboarding condition = new HrOnboarding();
        if (query != null) {
            condition.setCandidateId(query.getCandidateId());
            condition.setName(query.getName());
            condition.setPhone(query.getPhone());
            condition.setDeptId(query.getDeptId());
            condition.setPostId(query.getPostId());
            condition.setLevelId(query.getLevelId());
            condition.setEmployeeNo(query.getEmployeeNo());
            condition.setApprovalStatus(query.getStatus());
        }
        return onboardingRepository.selectPage(num, size, condition);
    }

    @Override
    public HrOnboarding detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrOnboardingCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("入职单信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("请填写候选人姓名");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrOnboarding entity = new HrOnboarding();
        entity.setCandidateId(cmd.getCandidateId());
        entity.setName(cmd.getName().trim());
        entity.setPhone(cmd.getPhone());
        entity.setDeptId(cmd.getDeptId());
        entity.setPostId(cmd.getPostId());
        entity.setLevelId(cmd.getLevelId());
        entity.setPlannedEntryDate(HrDates.parse(cmd.getPlannedEntryDate(), "拟入职"));
        entity.setEmployeeNo(cmd.getEmployeeNo());
        entity.setProbationMonths(cmd.getProbationMonths());
        entity.setSalary(cmd.getSalary());
        entity.setChecklist(cmd.getChecklist());
        entity.setAttachments(cmd.getAttachments());
        entity.setRemark(cmd.getRemark());
        entity.setApprovalStatus(DOC_DRAFT);
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return onboardingRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrOnboardingCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("入职单 id 不能为空");
        }
        HrOnboarding exist = requireExists(cmd.getId());
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("请填写候选人姓名");
        }
        // 先读后改：不碰 candidateId/审批字段
        exist.setName(cmd.getName().trim());
        if (cmd.getPhone() != null) {
            exist.setPhone(cmd.getPhone());
        }
        if (cmd.getDeptId() != null) {
            exist.setDeptId(cmd.getDeptId());
        }
        if (cmd.getPostId() != null) {
            exist.setPostId(cmd.getPostId());
        }
        if (cmd.getLevelId() != null) {
            exist.setLevelId(cmd.getLevelId());
        }
        if (cmd.getPlannedEntryDate() != null) {
            exist.setPlannedEntryDate(HrDates.parse(cmd.getPlannedEntryDate(), "拟入职"));
        }
        if (cmd.getEmployeeNo() != null) {
            exist.setEmployeeNo(cmd.getEmployeeNo());
        }
        if (cmd.getProbationMonths() != null) {
            exist.setProbationMonths(cmd.getProbationMonths());
        }
        if (cmd.getSalary() != null) {
            exist.setSalary(cmd.getSalary());
        }
        if (cmd.getChecklist() != null) {
            exist.setChecklist(cmd.getChecklist());
        }
        if (cmd.getAttachments() != null) {
            exist.setAttachments(cmd.getAttachments());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (onboardingRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的入职单");
        }
        onboardingRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrOnboarding requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("入职单 id 不能为空");
        }
        HrOnboarding exist = onboardingRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }
}
package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import org.flowengine.hr.domain.core.repository.HrOnboardingRepository;
import org.flowengine.infrastructure.hr.mapper.HrOnboardingMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 入职单仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrOnboardingRepositoryImpl implements HrOnboardingRepository {

    private final HrOnboardingMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrOnboarding selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrOnboarding> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrOnboarding::getId, id)
                .eq(HrOnboarding::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrOnboarding> selectPage(int pageNum, int pageSize, HrOnboarding condition) {
        LambdaQueryWrapper<HrOnboarding> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrOnboarding::getCreateTime).orderByDesc(HrOnboarding::getId);
        Page<HrOnboarding> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrOnboarding entity) {
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        if (entity.getRevision() == null) {
            entity.setRevision(0);
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        mapper.insert(entity);
        return entity.getId();
    }

    @Override
    public int updateById(HrOnboarding entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrOnboarding> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrOnboarding::getId, entity.getId())
                .eq(HrOnboarding::getRevision, entity.getRevision())
                .eq(HrOnboarding::getDelFlag, NOT_DELETED)
                .set(HrOnboarding::getRevision, entity.getRevision() + 1)
                .set(HrOnboarding::getUpdateTime, LocalDateTime.now())
                .set(HrOnboarding::getCandidateId, entity.getCandidateId())
                .set(HrOnboarding::getName, entity.getName())
                .set(HrOnboarding::getPhone, entity.getPhone())
                .set(HrOnboarding::getDeptId, entity.getDeptId())
                .set(HrOnboarding::getPostId, entity.getPostId())
                .set(HrOnboarding::getLevelId, entity.getLevelId())
                .set(HrOnboarding::getPlannedEntryDate, entity.getPlannedEntryDate())
                .set(HrOnboarding::getEmployeeNo, entity.getEmployeeNo())
                .set(HrOnboarding::getUserId, entity.getUserId())
                .set(HrOnboarding::getProbationMonths, entity.getProbationMonths())
                .set(HrOnboarding::getSalary, entity.getSalary())
                .set(HrOnboarding::getChecklist, entity.getChecklist())
                .set(HrOnboarding::getAttachments, entity.getAttachments())
                .set(HrOnboarding::getApprovalStatus, entity.getApprovalStatus())
                .set(HrOnboarding::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrOnboarding::getApprovedBy, entity.getApprovedBy())
                .set(HrOnboarding::getApprovedTime, entity.getApprovedTime())
                .set(HrOnboarding::getApprovalComment, entity.getApprovalComment())
                .set(HrOnboarding::getRemark, entity.getRemark())
                .set(HrOnboarding::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrOnboarding> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrOnboarding::getId, ids)
                .eq(HrOnboarding::getDelFlag, NOT_DELETED)
                .set(HrOnboarding::getDelFlag, DELETED)
                .set(HrOnboarding::getUpdateBy, operator)
                .set(HrOnboarding::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrOnboarding> buildWrapper(HrOnboarding condition) {
        LambdaQueryWrapper<HrOnboarding> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrOnboarding::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getCandidateId() != null, HrOnboarding::getCandidateId, condition.getCandidateId())
                .like(StringUtils.isNotBlank(condition.getName()), HrOnboarding::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getPhone()), HrOnboarding::getPhone, condition.getPhone())
                .eq(condition.getDeptId() != null, HrOnboarding::getDeptId, condition.getDeptId())
                .eq(condition.getPostId() != null, HrOnboarding::getPostId, condition.getPostId())
                .eq(condition.getLevelId() != null, HrOnboarding::getLevelId, condition.getLevelId())
                .eq(condition.getPlannedEntryDate() != null, HrOnboarding::getPlannedEntryDate, condition.getPlannedEntryDate())
                .eq(StringUtils.isNotBlank(condition.getEmployeeNo()), HrOnboarding::getEmployeeNo, condition.getEmployeeNo())
                .eq(StringUtils.isNotBlank(condition.getApprovalStatus()), HrOnboarding::getApprovalStatus, condition.getApprovalStatus());
        return wrapper;
    }
}

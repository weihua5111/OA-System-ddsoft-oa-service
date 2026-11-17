package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrContract;
import org.flowengine.hr.domain.core.repository.HrContractRepository;
import org.flowengine.infrastructure.hr.mapper.HrContractMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工合同仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrContractRepositoryImpl implements HrContractRepository {

    private final HrContractMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrContract selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrContract> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrContract::getId, id)
                .eq(HrContract::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrContract> selectPage(int pageNum, int pageSize, HrContract condition) {
        LambdaQueryWrapper<HrContract> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrContract::getCreateTime).orderByDesc(HrContract::getId);
        Page<HrContract> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrContract entity) {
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
    public int updateById(HrContract entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrContract> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrContract::getId, entity.getId())
                .eq(HrContract::getRevision, entity.getRevision())
                .eq(HrContract::getDelFlag, NOT_DELETED)
                .set(HrContract::getRevision, entity.getRevision() + 1)
                .set(HrContract::getUpdateTime, LocalDateTime.now())
                .set(HrContract::getUserId, entity.getUserId())
                .set(HrContract::getType, entity.getType())
                .set(HrContract::getSignDate, entity.getSignDate())
                .set(HrContract::getStartDate, entity.getStartDate())
                .set(HrContract::getEndDate, entity.getEndDate())
                .set(HrContract::getSignTimes, entity.getSignTimes())
                .set(HrContract::getParentId, entity.getParentId())
                .set(HrContract::getContractStatus, entity.getContractStatus())
                .set(HrContract::getAttachments, entity.getAttachments())
                .set(HrContract::getApprovalStatus, entity.getApprovalStatus())
                .set(HrContract::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrContract::getApprovedBy, entity.getApprovedBy())
                .set(HrContract::getApprovedTime, entity.getApprovedTime())
                .set(HrContract::getApprovalComment, entity.getApprovalComment())
                .set(HrContract::getRemark, entity.getRemark())
                .set(HrContract::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrContract> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrContract::getId, ids)
                .eq(HrContract::getDelFlag, NOT_DELETED)
                .set(HrContract::getDelFlag, DELETED)
                .set(HrContract::getUpdateBy, operator)
                .set(HrContract::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrContract> selectByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrContract> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrContract::getUserId, userId)
                .eq(HrContract::getDelFlag, NOT_DELETED)
                .orderByDesc(HrContract::getStartDate)
                .orderByDesc(HrContract::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<HrContract> selectExpiring(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrContract> wrapper = new LambdaQueryWrapper<>();
        wrapper.between(HrContract::getEndDate, from, to)
                .in(HrContract::getContractStatus, List.of("active", "expiring"))
                .eq(HrContract::getDelFlag, NOT_DELETED)
                .orderByAsc(HrContract::getEndDate)
                .orderByAsc(HrContract::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrContract> buildWrapper(HrContract condition) {
        LambdaQueryWrapper<HrContract> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrContract::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrContract::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getType()), HrContract::getType, condition.getType())
                .eq(condition.getEndDate() != null, HrContract::getEndDate, condition.getEndDate())
                .eq(condition.getParentId() != null, HrContract::getParentId, condition.getParentId())
                .eq(StringUtils.isNotBlank(condition.getContractStatus()), HrContract::getContractStatus, condition.getContractStatus())
                .eq(StringUtils.isNotBlank(condition.getApprovalStatus()), HrContract::getApprovalStatus, condition.getApprovalStatus());
        return wrapper;
    }
}

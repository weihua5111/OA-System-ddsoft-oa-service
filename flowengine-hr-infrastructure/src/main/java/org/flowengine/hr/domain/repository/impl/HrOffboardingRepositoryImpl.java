package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrOffboarding;
import org.flowengine.hr.domain.core.repository.HrOffboardingRepository;
import org.flowengine.infrastructure.hr.mapper.HrOffboardingMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 离职单仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrOffboardingRepositoryImpl implements HrOffboardingRepository {

    private final HrOffboardingMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrOffboarding selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrOffboarding> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrOffboarding::getId, id)
                .eq(HrOffboarding::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrOffboarding> selectPage(int pageNum, int pageSize, HrOffboarding condition) {
        LambdaQueryWrapper<HrOffboarding> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrOffboarding::getCreateTime).orderByDesc(HrOffboarding::getId);
        Page<HrOffboarding> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrOffboarding entity) {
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
    public int updateById(HrOffboarding entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrOffboarding> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrOffboarding::getId, entity.getId())
                .eq(HrOffboarding::getRevision, entity.getRevision())
                .eq(HrOffboarding::getDelFlag, NOT_DELETED)
                .set(HrOffboarding::getRevision, entity.getRevision() + 1)
                .set(HrOffboarding::getUpdateTime, LocalDateTime.now())
                .set(HrOffboarding::getUserId, entity.getUserId())
                .set(HrOffboarding::getType, entity.getType())
                .set(HrOffboarding::getLastWorkDate, entity.getLastWorkDate())
                .set(HrOffboarding::getReason, entity.getReason())
                .set(HrOffboarding::getHandover, entity.getHandover())
                .set(HrOffboarding::getSettlementDays, entity.getSettlementDays())
                .set(HrOffboarding::getAttachments, entity.getAttachments())
                .set(HrOffboarding::getApprovalStatus, entity.getApprovalStatus())
                .set(HrOffboarding::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrOffboarding::getApprovedBy, entity.getApprovedBy())
                .set(HrOffboarding::getApprovedTime, entity.getApprovedTime())
                .set(HrOffboarding::getApprovalComment, entity.getApprovalComment())
                .set(HrOffboarding::getRemark, entity.getRemark())
                .set(HrOffboarding::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrOffboarding> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrOffboarding::getId, ids)
                .eq(HrOffboarding::getDelFlag, NOT_DELETED)
                .set(HrOffboarding::getDelFlag, DELETED)
                .set(HrOffboarding::getUpdateBy, operator)
                .set(HrOffboarding::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrOffboarding> buildWrapper(HrOffboarding condition) {
        LambdaQueryWrapper<HrOffboarding> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrOffboarding::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrOffboarding::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getType()), HrOffboarding::getType, condition.getType())
                .eq(condition.getLastWorkDate() != null, HrOffboarding::getLastWorkDate, condition.getLastWorkDate())
                .eq(StringUtils.isNotBlank(condition.getApprovalStatus()), HrOffboarding::getApprovalStatus, condition.getApprovalStatus());
        return wrapper;
    }
}

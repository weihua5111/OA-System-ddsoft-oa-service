package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrRegularization;
import org.flowengine.hr.domain.core.repository.HrRegularizationRepository;
import org.flowengine.infrastructure.hr.mapper.HrRegularizationMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 转正单仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrRegularizationRepositoryImpl implements HrRegularizationRepository {

    private final HrRegularizationMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrRegularization selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrRegularization> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrRegularization::getId, id)
                .eq(HrRegularization::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrRegularization> selectPage(int pageNum, int pageSize, HrRegularization condition) {
        LambdaQueryWrapper<HrRegularization> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrRegularization::getCreateTime).orderByDesc(HrRegularization::getId);
        Page<HrRegularization> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrRegularization entity) {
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
    public int updateById(HrRegularization entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrRegularization> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrRegularization::getId, entity.getId())
                .eq(HrRegularization::getRevision, entity.getRevision())
                .eq(HrRegularization::getDelFlag, NOT_DELETED)
                .set(HrRegularization::getRevision, entity.getRevision() + 1)
                .set(HrRegularization::getUpdateTime, LocalDateTime.now())
                .set(HrRegularization::getUserId, entity.getUserId())
                .set(HrRegularization::getRegularDate, entity.getRegularDate())
                .set(HrRegularization::getNewLevelId, entity.getNewLevelId())
                .set(HrRegularization::getNewSalary, entity.getNewSalary())
                .set(HrRegularization::getSummary, entity.getSummary())
                .set(HrRegularization::getEvaluation, entity.getEvaluation())
                .set(HrRegularization::getApprovalStatus, entity.getApprovalStatus())
                .set(HrRegularization::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrRegularization::getApprovedBy, entity.getApprovedBy())
                .set(HrRegularization::getApprovedTime, entity.getApprovedTime())
                .set(HrRegularization::getApprovalComment, entity.getApprovalComment())
                .set(HrRegularization::getRemark, entity.getRemark())
                .set(HrRegularization::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrRegularization> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrRegularization::getId, ids)
                .eq(HrRegularization::getDelFlag, NOT_DELETED)
                .set(HrRegularization::getDelFlag, DELETED)
                .set(HrRegularization::getUpdateBy, operator)
                .set(HrRegularization::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrRegularization> buildWrapper(HrRegularization condition) {
        LambdaQueryWrapper<HrRegularization> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrRegularization::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrRegularization::getUserId, condition.getUserId())
                .eq(condition.getRegularDate() != null, HrRegularization::getRegularDate, condition.getRegularDate())
                .eq(condition.getNewLevelId() != null, HrRegularization::getNewLevelId, condition.getNewLevelId())
                .eq(StringUtils.isNotBlank(condition.getApprovalStatus()), HrRegularization::getApprovalStatus, condition.getApprovalStatus());
        return wrapper;
    }
}

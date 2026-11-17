package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;
import org.flowengine.hr.domain.core.repository.HrSalaryHistoryRepository;
import org.flowengine.infrastructure.hr.mapper.HrSalaryHistoryMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 薪资沿革仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件（不加 @TableLogic）。<b>只写不改</b>：不提供 update/deleteByIds。
 */
@RequiredArgsConstructor
@Repository
public class HrSalaryHistoryRepositoryImpl implements HrSalaryHistoryRepository {

    private final HrSalaryHistoryMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public HrSalaryHistory selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrSalaryHistory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryHistory::getId, id)
                .eq(HrSalaryHistory::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrSalaryHistory> selectPage(int pageNum, int pageSize, HrSalaryHistory condition) {
        LambdaQueryWrapper<HrSalaryHistory> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrSalaryHistory::getCreateTime).orderByDesc(HrSalaryHistory::getId);
        Page<HrSalaryHistory> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long append(HrSalaryHistory entity) {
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
    public List<HrSalaryHistory> selectByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrSalaryHistory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryHistory::getUserId, userId)
                .eq(HrSalaryHistory::getDelFlag, NOT_DELETED)
                .orderByAsc(HrSalaryHistory::getEffectDate)
                .orderByAsc(HrSalaryHistory::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrSalaryHistory> buildWrapper(HrSalaryHistory condition) {
        LambdaQueryWrapper<HrSalaryHistory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryHistory::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrSalaryHistory::getUserId, condition.getUserId())
                .eq(condition.getEffectDate() != null, HrSalaryHistory::getEffectDate, condition.getEffectDate())
                .eq(StringUtils.isNotBlank(condition.getSourceDoc()), HrSalaryHistory::getSourceDoc, condition.getSourceDoc());
        return wrapper;
    }
}

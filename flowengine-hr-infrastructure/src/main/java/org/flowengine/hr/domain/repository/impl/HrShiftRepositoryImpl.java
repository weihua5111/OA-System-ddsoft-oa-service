package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.attendance.repository.HrShiftRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.infrastructure.hr.mapper.HrShiftMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 考勤班次仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrShiftRepositoryImpl implements HrShiftRepository {

    private final HrShiftMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrShift selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrShift> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrShift::getId, id)
                .eq(HrShift::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrShift> selectPage(int pageNum, int pageSize, HrShift condition) {
        LambdaQueryWrapper<HrShift> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrShift::getCreateTime).orderByDesc(HrShift::getId);
        Page<HrShift> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrShift entity) {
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
    public int updateById(HrShift entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrShift> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrShift::getId, entity.getId())
                .eq(HrShift::getRevision, entity.getRevision())
                .eq(HrShift::getDelFlag, NOT_DELETED)
                .set(HrShift::getRevision, entity.getRevision() + 1)
                .set(HrShift::getUpdateTime, LocalDateTime.now())
                .set(HrShift::getName, entity.getName())
                .set(HrShift::getWorkStart, entity.getWorkStart())
                .set(HrShift::getWorkEnd, entity.getWorkEnd())
                .set(HrShift::getFlexMinutes, entity.getFlexMinutes())
                .set(HrShift::getBreakStart, entity.getBreakStart())
                .set(HrShift::getBreakEnd, entity.getBreakEnd())
                .set(HrShift::getLateThreshold, entity.getLateThreshold())
                .set(HrShift::getEarlyThreshold, entity.getEarlyThreshold())
                .set(HrShift::getRemark, entity.getRemark())
                .set(HrShift::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrShift> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrShift::getId, ids)
                .eq(HrShift::getDelFlag, NOT_DELETED)
                .set(HrShift::getDelFlag, DELETED)
                .set(HrShift::getUpdateBy, operator)
                .set(HrShift::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrShift> buildWrapper(HrShift condition) {
        LambdaQueryWrapper<HrShift> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrShift::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .like(StringUtils.isNotBlank(condition.getName()), HrShift::getName, condition.getName());
        return wrapper;
    }
}

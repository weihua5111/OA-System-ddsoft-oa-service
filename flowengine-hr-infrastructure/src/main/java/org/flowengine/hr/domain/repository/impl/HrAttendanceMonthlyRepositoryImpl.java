package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceMonthly;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceMonthlyRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.infrastructure.hr.mapper.HrAttendanceMonthlyMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 考勤月报仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改；
 * locked/locked_by/locked_time 是业务列随整行 SET，锁定后禁改由规则层把关。
 */
@RequiredArgsConstructor
@Repository
public class HrAttendanceMonthlyRepositoryImpl implements HrAttendanceMonthlyRepository {

    private final HrAttendanceMonthlyMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrAttendanceMonthly selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrAttendanceMonthly> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrAttendanceMonthly::getId, id)
                .eq(HrAttendanceMonthly::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrAttendanceMonthly> selectPage(int pageNum, int pageSize, HrAttendanceMonthly condition) {
        LambdaQueryWrapper<HrAttendanceMonthly> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrAttendanceMonthly::getCreateTime).orderByDesc(HrAttendanceMonthly::getId);
        Page<HrAttendanceMonthly> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrAttendanceMonthly entity) {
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
    public int updateById(HrAttendanceMonthly entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrAttendanceMonthly> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrAttendanceMonthly::getId, entity.getId())
                .eq(HrAttendanceMonthly::getRevision, entity.getRevision())
                .eq(HrAttendanceMonthly::getDelFlag, NOT_DELETED)
                .set(HrAttendanceMonthly::getRevision, entity.getRevision() + 1)
                .set(HrAttendanceMonthly::getUpdateTime, LocalDateTime.now())
                .set(HrAttendanceMonthly::getUserId, entity.getUserId())
                .set(HrAttendanceMonthly::getMonth, entity.getMonth())
                .set(HrAttendanceMonthly::getShouldDays, entity.getShouldDays())
                .set(HrAttendanceMonthly::getActualDays, entity.getActualDays())
                .set(HrAttendanceMonthly::getLateCount, entity.getLateCount())
                .set(HrAttendanceMonthly::getEarlyCount, entity.getEarlyCount())
                .set(HrAttendanceMonthly::getAbsentCount, entity.getAbsentCount())
                .set(HrAttendanceMonthly::getLeaveHours, entity.getLeaveHours())
                .set(HrAttendanceMonthly::getOvertimeHours, entity.getOvertimeHours())
                .set(HrAttendanceMonthly::getLocked, entity.getLocked())
                .set(HrAttendanceMonthly::getLockedBy, entity.getLockedBy())
                .set(HrAttendanceMonthly::getLockedTime, entity.getLockedTime())
                .set(HrAttendanceMonthly::getRemark, entity.getRemark())
                .set(HrAttendanceMonthly::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrAttendanceMonthly> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrAttendanceMonthly::getId, ids)
                .eq(HrAttendanceMonthly::getDelFlag, NOT_DELETED)
                .set(HrAttendanceMonthly::getDelFlag, DELETED)
                .set(HrAttendanceMonthly::getUpdateBy, operator)
                .set(HrAttendanceMonthly::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public HrAttendanceMonthly selectByUserMonth(Long userId, String month) {
        if (userId == null || StringUtils.isBlank(month)) {
            return null;
        }
        LambdaQueryWrapper<HrAttendanceMonthly> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrAttendanceMonthly::getUserId, userId)
                .eq(HrAttendanceMonthly::getMonth, month)
                .eq(HrAttendanceMonthly::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    private LambdaQueryWrapper<HrAttendanceMonthly> buildWrapper(HrAttendanceMonthly condition) {
        LambdaQueryWrapper<HrAttendanceMonthly> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrAttendanceMonthly::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrAttendanceMonthly::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getMonth()), HrAttendanceMonthly::getMonth, condition.getMonth())
                .eq(condition.getLocked() != null, HrAttendanceMonthly::getLocked, condition.getLocked());
        return wrapper;
    }
}

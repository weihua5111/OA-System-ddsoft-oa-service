package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceDaily;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceDailyRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.infrastructure.hr.mapper.HrAttendanceDailyMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 考勤日汇总仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrAttendanceDailyRepositoryImpl implements HrAttendanceDailyRepository {

    private final HrAttendanceDailyMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrAttendanceDaily selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrAttendanceDaily> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrAttendanceDaily::getId, id)
                .eq(HrAttendanceDaily::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrAttendanceDaily> selectPage(int pageNum, int pageSize, HrAttendanceDaily condition) {
        LambdaQueryWrapper<HrAttendanceDaily> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrAttendanceDaily::getCreateTime).orderByDesc(HrAttendanceDaily::getId);
        Page<HrAttendanceDaily> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrAttendanceDaily entity) {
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
    public int updateById(HrAttendanceDaily entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrAttendanceDaily> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrAttendanceDaily::getId, entity.getId())
                .eq(HrAttendanceDaily::getRevision, entity.getRevision())
                .eq(HrAttendanceDaily::getDelFlag, NOT_DELETED)
                .set(HrAttendanceDaily::getRevision, entity.getRevision() + 1)
                .set(HrAttendanceDaily::getUpdateTime, LocalDateTime.now())
                .set(HrAttendanceDaily::getUserId, entity.getUserId())
                .set(HrAttendanceDaily::getWorkDate, entity.getWorkDate())
                .set(HrAttendanceDaily::getShiftId, entity.getShiftId())
                .set(HrAttendanceDaily::getStatus, entity.getStatus())
                .set(HrAttendanceDaily::getWorkHours, entity.getWorkHours())
                .set(HrAttendanceDaily::getLateMinutes, entity.getLateMinutes())
                .set(HrAttendanceDaily::getEarlyMinutes, entity.getEarlyMinutes())
                .set(HrAttendanceDaily::getRemark, entity.getRemark())
                .set(HrAttendanceDaily::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrAttendanceDaily> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrAttendanceDaily::getId, ids)
                .eq(HrAttendanceDaily::getDelFlag, NOT_DELETED)
                .set(HrAttendanceDaily::getDelFlag, DELETED)
                .set(HrAttendanceDaily::getUpdateBy, operator)
                .set(HrAttendanceDaily::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public HrAttendanceDaily selectByUserDate(Long userId, LocalDate workDate) {
        if (userId == null || workDate == null) {
            return null;
        }
        LambdaQueryWrapper<HrAttendanceDaily> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrAttendanceDaily::getUserId, userId)
                .eq(HrAttendanceDaily::getWorkDate, workDate)
                .eq(HrAttendanceDaily::getDelFlag, NOT_DELETED)
                // 20261117-chenweihua（T5 承接 T2 审查 Minor-2）：id 倒序 tie-breaker——库无 (user_id, work_date)
                // 唯一索引（V20261117_04 仅普通索引），并发双插窗口下多行时确定性取最新行，upsert 不漂移
                .orderByDesc(HrAttendanceDaily::getId)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<HrAttendanceDaily> selectByUserDateRange(Long userId, LocalDate from, LocalDate to) {
        if (userId == null || from == null || to == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrAttendanceDaily> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrAttendanceDaily::getUserId, userId)
                .ge(HrAttendanceDaily::getWorkDate, from)
                .le(HrAttendanceDaily::getWorkDate, to)
                .eq(HrAttendanceDaily::getDelFlag, NOT_DELETED)
                .orderByAsc(HrAttendanceDaily::getWorkDate)
                .orderByAsc(HrAttendanceDaily::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrAttendanceDaily> buildWrapper(HrAttendanceDaily condition) {
        LambdaQueryWrapper<HrAttendanceDaily> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrAttendanceDaily::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrAttendanceDaily::getUserId, condition.getUserId())
                .eq(condition.getWorkDate() != null, HrAttendanceDaily::getWorkDate, condition.getWorkDate())
                .eq(condition.getShiftId() != null, HrAttendanceDaily::getShiftId, condition.getShiftId())
                .eq(StringUtils.isNotBlank(condition.getStatus()), HrAttendanceDaily::getStatus, condition.getStatus());
        return wrapper;
    }
}

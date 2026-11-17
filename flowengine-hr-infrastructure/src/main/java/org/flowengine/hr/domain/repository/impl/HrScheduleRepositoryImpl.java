package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.hr.domain.attendance.entity.HrSchedule;
import org.flowengine.hr.domain.attendance.repository.HrScheduleRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.infrastructure.hr.mapper.HrScheduleMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 排班仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrScheduleRepositoryImpl implements HrScheduleRepository {

    private final HrScheduleMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrSchedule selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrSchedule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSchedule::getId, id)
                .eq(HrSchedule::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrSchedule> selectPage(int pageNum, int pageSize, HrSchedule condition) {
        LambdaQueryWrapper<HrSchedule> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrSchedule::getCreateTime).orderByDesc(HrSchedule::getId);
        Page<HrSchedule> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrSchedule entity) {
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
    public int updateById(HrSchedule entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrSchedule> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrSchedule::getId, entity.getId())
                .eq(HrSchedule::getRevision, entity.getRevision())
                .eq(HrSchedule::getDelFlag, NOT_DELETED)
                .set(HrSchedule::getRevision, entity.getRevision() + 1)
                .set(HrSchedule::getUpdateTime, LocalDateTime.now())
                .set(HrSchedule::getUserId, entity.getUserId())
                .set(HrSchedule::getWorkDate, entity.getWorkDate())
                .set(HrSchedule::getShiftId, entity.getShiftId())
                .set(HrSchedule::getRemark, entity.getRemark())
                .set(HrSchedule::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrSchedule> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrSchedule::getId, ids)
                .eq(HrSchedule::getDelFlag, NOT_DELETED)
                .set(HrSchedule::getDelFlag, DELETED)
                .set(HrSchedule::getUpdateBy, operator)
                .set(HrSchedule::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public HrSchedule selectByUserDate(Long userId, LocalDate workDate) {
        if (userId == null || workDate == null) {
            return null;
        }
        LambdaQueryWrapper<HrSchedule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSchedule::getUserId, userId)
                .eq(HrSchedule::getWorkDate, workDate)
                .eq(HrSchedule::getDelFlag, NOT_DELETED)
                // 20261117-chenweihua（T5 承接 T2 审查 Minor-2）：id 倒序 tie-breaker——同人同日多行时
                // 确定性取最新排班行（库无唯一索引，LIMIT 1 无排序时取行不确定）
                .orderByDesc(HrSchedule::getId)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    private LambdaQueryWrapper<HrSchedule> buildWrapper(HrSchedule condition) {
        LambdaQueryWrapper<HrSchedule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSchedule::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrSchedule::getUserId, condition.getUserId())
                .eq(condition.getWorkDate() != null, HrSchedule::getWorkDate, condition.getWorkDate())
                .eq(condition.getShiftId() != null, HrSchedule::getShiftId, condition.getShiftId());
        return wrapper;
    }
}

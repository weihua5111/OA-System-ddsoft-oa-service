package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalance;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.infrastructure.hr.mapper.HrLeaveBalanceMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 假期余额仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 余额扣减/冻结并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrLeaveBalanceRepositoryImpl implements HrLeaveBalanceRepository {

    private final HrLeaveBalanceMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrLeaveBalance selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrLeaveBalance> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrLeaveBalance::getId, id)
                .eq(HrLeaveBalance::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrLeaveBalance> selectPage(int pageNum, int pageSize, HrLeaveBalance condition) {
        LambdaQueryWrapper<HrLeaveBalance> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrLeaveBalance::getCreateTime).orderByDesc(HrLeaveBalance::getId);
        Page<HrLeaveBalance> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrLeaveBalance entity) {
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
    public int updateById(HrLeaveBalance entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrLeaveBalance> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrLeaveBalance::getId, entity.getId())
                .eq(HrLeaveBalance::getRevision, entity.getRevision())
                .eq(HrLeaveBalance::getDelFlag, NOT_DELETED)
                .set(HrLeaveBalance::getRevision, entity.getRevision() + 1)
                .set(HrLeaveBalance::getUpdateTime, LocalDateTime.now())
                .set(HrLeaveBalance::getUserId, entity.getUserId())
                .set(HrLeaveBalance::getLeaveTypeId, entity.getLeaveTypeId())
                .set(HrLeaveBalance::getYear, entity.getYear())
                .set(HrLeaveBalance::getQuota, entity.getQuota())
                .set(HrLeaveBalance::getUsed, entity.getUsed())
                .set(HrLeaveBalance::getFrozen, entity.getFrozen())
                .set(HrLeaveBalance::getRemark, entity.getRemark())
                .set(HrLeaveBalance::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrLeaveBalance> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrLeaveBalance::getId, ids)
                .eq(HrLeaveBalance::getDelFlag, NOT_DELETED)
                .set(HrLeaveBalance::getDelFlag, DELETED)
                .set(HrLeaveBalance::getUpdateBy, operator)
                .set(HrLeaveBalance::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public HrLeaveBalance selectByUserTypeYear(Long userId, Long leaveTypeId, Integer year) {
        if (userId == null || leaveTypeId == null || year == null) {
            return null;
        }
        LambdaQueryWrapper<HrLeaveBalance> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrLeaveBalance::getUserId, userId)
                .eq(HrLeaveBalance::getLeaveTypeId, leaveTypeId)
                .eq(HrLeaveBalance::getYear, year)
                .eq(HrLeaveBalance::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    private LambdaQueryWrapper<HrLeaveBalance> buildWrapper(HrLeaveBalance condition) {
        LambdaQueryWrapper<HrLeaveBalance> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrLeaveBalance::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrLeaveBalance::getUserId, condition.getUserId())
                .eq(condition.getLeaveTypeId() != null, HrLeaveBalance::getLeaveTypeId, condition.getLeaveTypeId())
                .eq(condition.getYear() != null, HrLeaveBalance::getYear, condition.getYear());
        return wrapper;
    }
}

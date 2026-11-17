package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalanceLog;
import org.flowengine.hr.domain.attendance.repository.HrLeaveBalanceLogRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.infrastructure.hr.mapper.HrLeaveBalanceLogMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 假期余额账本仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件（不加 @TableLogic）。<b>只写不改</b>：不提供 update/deleteByIds（照 B0 log 口径）。
 */
@RequiredArgsConstructor
@Repository
public class HrLeaveBalanceLogRepositoryImpl implements HrLeaveBalanceLogRepository {

    private final HrLeaveBalanceLogMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public HrLeaveBalanceLog selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrLeaveBalanceLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrLeaveBalanceLog::getId, id)
                .eq(HrLeaveBalanceLog::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrLeaveBalanceLog> selectPage(int pageNum, int pageSize, HrLeaveBalanceLog condition) {
        LambdaQueryWrapper<HrLeaveBalanceLog> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrLeaveBalanceLog::getCreateTime).orderByDesc(HrLeaveBalanceLog::getId);
        Page<HrLeaveBalanceLog> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long append(HrLeaveBalanceLog entity) {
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

    private LambdaQueryWrapper<HrLeaveBalanceLog> buildWrapper(HrLeaveBalanceLog condition) {
        LambdaQueryWrapper<HrLeaveBalanceLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrLeaveBalanceLog::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getBalanceId() != null, HrLeaveBalanceLog::getBalanceId, condition.getBalanceId())
                .eq(StringUtils.isNotBlank(condition.getKind()), HrLeaveBalanceLog::getKind, condition.getKind())
                .eq(StringUtils.isNotBlank(condition.getSourceDoc()), HrLeaveBalanceLog::getSourceDoc, condition.getSourceDoc());
        return wrapper;
    }
}

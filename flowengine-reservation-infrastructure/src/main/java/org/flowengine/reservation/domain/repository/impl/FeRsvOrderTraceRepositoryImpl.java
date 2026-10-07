package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvOrderChange;
import org.flowengine.reservation.domain.entity.FeRsvOrderTrace;
import org.flowengine.reservation.domain.repository.FeRsvOrderTraceRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderChangeMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderTraceMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 轨迹与变更记录仓储实现。
 * 20261007-chenweihua：轨迹表没有 del_flag，也不提供更新方法——
 * 审计数据一旦可改就失去意义，所以本实现刻意不暴露 update。
 * 变更记录同理：改约前后值若能被改写，「这个名额为什么被占了两次」就再也查不清了。
 */
@Repository
@RequiredArgsConstructor
public class FeRsvOrderTraceRepositoryImpl implements FeRsvOrderTraceRepository {

    private final FeRsvOrderTraceMapper traceMapper;
    private final FeRsvOrderChangeMapper changeMapper;

    @Override
    public int insertTrace(FeRsvOrderTrace trace) {
        return traceMapper.insert(trace);
    }

    @Override
    public List<FeRsvOrderTrace> listTrace(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderTrace> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderTrace::getOrderId, orderId).orderByAsc(FeRsvOrderTrace::getId);
        return traceMapper.selectList(wrapper);
    }

    @Override
    public int insertChange(FeRsvOrderChange change) {
        return changeMapper.insert(change);
    }

    @Override
    public List<FeRsvOrderChange> listChange(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderChange> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderChange::getOrderId, orderId).orderByAsc(FeRsvOrderChange::getId);
        return changeMapper.selectList(wrapper);
    }

    @Override
    public long countChange(Long orderId, String changeType) {
        LambdaQueryWrapper<FeRsvOrderChange> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderChange::getOrderId, orderId)
            .eq(FeRsvOrderChange::getChangeType, changeType);
        return changeMapper.selectCount(wrapper);
    }
}

package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvGrabPool;
import org.flowengine.reservation.domain.entity.FeRsvOrderConfirm;
import org.flowengine.reservation.domain.entity.FeRsvOrderDispatch;
import org.flowengine.reservation.domain.entity.FeRsvOrderTask;
import org.flowengine.reservation.domain.repository.FeRsvOrderDispatchRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvGrabPoolMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderConfirmMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderDispatchMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderTaskMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvOrderDispatchConverter;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvOrderConfirmConverter;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvOrderTaskConverter;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvGrabPoolConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderDispatchPO;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderConfirmPO;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderTaskPO;
import org.flowengine.reservation.infrastructure.persistence.FeRsvGrabPoolPO;

/**
 * 派单 / 确认 / 待办 / 抢单池仓储实现。
 * 20261007-chenweihua：抢单的 {@link #claimGrabPool} 是本类最关键的一条语句——
 * 必须是单条条件更新而不是「先查状态再写」，理由与时段扣减完全一致：
 * 先查后写会让两个人同时看到「在池中」，后写的覆盖先写的，
 * 先点的人拿到成功提示却被别人的名字顶掉，这种损失无法补偿。
 */
@Repository
@RequiredArgsConstructor
public class FeRsvOrderDispatchRepositoryImpl implements FeRsvOrderDispatchRepository {

    private final FeRsvOrderDispatchMapper dispatchMapper;
    private final FeRsvOrderConfirmMapper confirmMapper;
    private final FeRsvOrderTaskMapper taskMapper;
    private final FeRsvGrabPoolMapper grabPoolMapper;

    private static final String NOT_DELETED = "0";
    private static final String POOL_IN = "in_pool";
    private static final String POOL_CLAIMED = "claimed";
    private static final String DISPATCH_PENDING = "pending";

    @Override
    public int insertDispatch(FeRsvOrderDispatch dispatch) {
        return dispatchMapper.insert(FeRsvOrderDispatchConverter.toPO(dispatch));
    }

    @Override
    public int updateDispatch(FeRsvOrderDispatch dispatch) {
        LambdaUpdateWrapper<FeRsvOrderDispatchPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvOrderDispatchPO::getId, dispatch.getId());
        return dispatchMapper.update(FeRsvOrderDispatchConverter.toPO(dispatch), wrapper);
    }

    @Override
    public List<FeRsvOrderDispatch> listDispatch(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderDispatchPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderDispatchPO::getOrderId, orderId).orderByAsc(FeRsvOrderDispatchPO::getSeq);
        return dispatchMapper.selectList(wrapper).stream().map(FeRsvOrderDispatchConverter::toDomain).toList();
    }

    @Override
    public FeRsvOrderDispatch selectPendingDispatch(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderDispatchPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderDispatchPO::getOrderId, orderId)
            .eq(FeRsvOrderDispatchPO::getAcceptStatus, DISPATCH_PENDING)
            .orderByDesc(FeRsvOrderDispatchPO::getSeq)
            .last("LIMIT 1");
        return FeRsvOrderDispatchConverter.toDomain(dispatchMapper.selectOne(wrapper));
    }

    @Override
    public long countDispatch(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderDispatchPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderDispatchPO::getOrderId, orderId);
        return dispatchMapper.selectCount(wrapper);
    }

    @Override
    public int insertConfirm(FeRsvOrderConfirm confirm) {
        return confirmMapper.insert(FeRsvOrderConfirmConverter.toPO(confirm));
    }

    @Override
    public List<FeRsvOrderConfirm> listConfirm(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderConfirmPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderConfirmPO::getOrderId, orderId).orderByAsc(FeRsvOrderConfirmPO::getId);
        return confirmMapper.selectList(wrapper).stream().map(FeRsvOrderConfirmConverter::toDomain).toList();
    }

    @Override
    public int insertTask(FeRsvOrderTask task) {
        return taskMapper.insert(FeRsvOrderTaskConverter.toPO(task));
    }

    @Override
    public int updateTask(FeRsvOrderTask task) {
        LambdaUpdateWrapper<FeRsvOrderTaskPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvOrderTaskPO::getId, task.getId()).eq(FeRsvOrderTaskPO::getDelFlag, NOT_DELETED);
        return taskMapper.update(FeRsvOrderTaskConverter.toPO(task), wrapper);
    }

    @Override
    public FeRsvOrderTask selectPendingTask(Long orderId, Long assigneeId, String taskType) {
        LambdaQueryWrapper<FeRsvOrderTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderTaskPO::getOrderId, orderId)
            .eq(FeRsvOrderTaskPO::getAssigneeId, assigneeId)
            .eq(FeRsvOrderTaskPO::getTaskType, taskType)
            .eq(FeRsvOrderTaskPO::getStatus, DISPATCH_PENDING)
            .eq(FeRsvOrderTaskPO::getDelFlag, NOT_DELETED)
            .last("LIMIT 1");
        return FeRsvOrderTaskConverter.toDomain(taskMapper.selectOne(wrapper));
    }

    @Override
    public FeRsvOrderTask selectTaskById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvOrderTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderTaskPO::getId, id)
            .eq(FeRsvOrderTaskPO::getDelFlag, NOT_DELETED)
            .last("LIMIT 1");
        return FeRsvOrderTaskConverter.toDomain(taskMapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvOrderTask> listTaskByAssignee(Long assigneeId, List<String> statuses) {
        LambdaQueryWrapper<FeRsvOrderTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderTaskPO::getAssigneeId, assigneeId)
            .eq(FeRsvOrderTaskPO::getDelFlag, NOT_DELETED)
            .in(statuses != null && !statuses.isEmpty(), FeRsvOrderTaskPO::getStatus, statuses)
            .orderByAsc(FeRsvOrderTaskPO::getDueTime);
        return taskMapper.selectList(wrapper).stream().map(FeRsvOrderTaskConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvOrderTask> listTaskByOrder(Long orderId, List<String> statuses) {
        LambdaQueryWrapper<FeRsvOrderTaskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderTaskPO::getOrderId, orderId)
            .eq(FeRsvOrderTaskPO::getDelFlag, NOT_DELETED)
            .in(statuses != null && !statuses.isEmpty(), FeRsvOrderTaskPO::getStatus, statuses)
            .orderByAsc(FeRsvOrderTaskPO::getDueTime);
        return taskMapper.selectList(wrapper).stream().map(FeRsvOrderTaskConverter::toDomain).toList();
    }

    @Override
    public int insertGrabPool(FeRsvGrabPool pool) {
        return grabPoolMapper.insert(FeRsvGrabPoolConverter.toPO(pool));
    }

    @Override
    public int claimGrabPool(Long orderId, Long userId, int expectVersion) {
        LambdaUpdateWrapper<FeRsvGrabPoolPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvGrabPoolPO::getOrderId, orderId)
            .eq(FeRsvGrabPoolPO::getStatus, POOL_IN)
            .eq(FeRsvGrabPoolPO::getVersion, expectVersion)
            .eq(FeRsvGrabPoolPO::getDelFlag, NOT_DELETED)
            .set(FeRsvGrabPoolPO::getClaimedBy, userId)
            .set(FeRsvGrabPoolPO::getClaimedTime, LocalDateTime.now())
            .set(FeRsvGrabPoolPO::getStatus, POOL_CLAIMED)
            .set(FeRsvGrabPoolPO::getVersion, expectVersion + 1)
            .set(FeRsvGrabPoolPO::getUpdateTime, LocalDateTime.now());
        return grabPoolMapper.update(FeRsvGrabPoolConverter.toPO(null), wrapper);
    }

    @Override
    public FeRsvGrabPool selectGrabPool(Long orderId) {
        LambdaQueryWrapper<FeRsvGrabPoolPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvGrabPoolPO::getOrderId, orderId)
            .eq(FeRsvGrabPoolPO::getDelFlag, NOT_DELETED)
            .last("LIMIT 1");
        return FeRsvGrabPoolConverter.toDomain(grabPoolMapper.selectOne(wrapper));
    }

    @Override
    public int updateGrabPool(FeRsvGrabPool pool) {
        LambdaUpdateWrapper<FeRsvGrabPoolPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvGrabPoolPO::getId, pool.getId()).eq(FeRsvGrabPoolPO::getDelFlag, NOT_DELETED);
        return grabPoolMapper.update(FeRsvGrabPoolConverter.toPO(pool), wrapper);
    }

    @Override
    public List<FeRsvGrabPool> listInPool(LocalDateTime deadline, int limit) {
        LambdaQueryWrapper<FeRsvGrabPoolPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvGrabPoolPO::getStatus, POOL_IN)
            .eq(FeRsvGrabPoolPO::getDelFlag, NOT_DELETED)
            .le(FeRsvGrabPoolPO::getGrabDeadline, deadline)
            .last("LIMIT " + Math.min(limit <= 0 ? 200 : limit, 500));
        return grabPoolMapper.selectList(wrapper).stream().map(FeRsvGrabPoolConverter::toDomain).toList();
    }
}

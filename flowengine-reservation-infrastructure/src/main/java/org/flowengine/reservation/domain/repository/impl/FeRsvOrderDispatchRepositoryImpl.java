package org.flowengine.reservation.domain.repository.impl;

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
        return dispatchMapper.insert(dispatch);
    }

    @Override
    public int updateDispatch(FeRsvOrderDispatch dispatch) {
        LambdaUpdateWrapper<FeRsvOrderDispatch> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvOrderDispatch::getId, dispatch.getId());
        return dispatchMapper.update(dispatch, wrapper);
    }

    @Override
    public List<FeRsvOrderDispatch> listDispatch(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderDispatch> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderDispatch::getOrderId, orderId).orderByAsc(FeRsvOrderDispatch::getSeq);
        return dispatchMapper.selectList(wrapper);
    }

    @Override
    public FeRsvOrderDispatch selectPendingDispatch(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderDispatch> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderDispatch::getOrderId, orderId)
            .eq(FeRsvOrderDispatch::getAcceptStatus, DISPATCH_PENDING)
            .orderByDesc(FeRsvOrderDispatch::getSeq)
            .last("LIMIT 1");
        return dispatchMapper.selectOne(wrapper);
    }

    @Override
    public long countDispatch(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderDispatch> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderDispatch::getOrderId, orderId);
        return dispatchMapper.selectCount(wrapper);
    }

    @Override
    public int insertConfirm(FeRsvOrderConfirm confirm) {
        return confirmMapper.insert(confirm);
    }

    @Override
    public List<FeRsvOrderConfirm> listConfirm(Long orderId) {
        LambdaQueryWrapper<FeRsvOrderConfirm> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderConfirm::getOrderId, orderId).orderByAsc(FeRsvOrderConfirm::getId);
        return confirmMapper.selectList(wrapper);
    }

    @Override
    public int insertTask(FeRsvOrderTask task) {
        return taskMapper.insert(task);
    }

    @Override
    public int updateTask(FeRsvOrderTask task) {
        LambdaUpdateWrapper<FeRsvOrderTask> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvOrderTask::getId, task.getId()).eq(FeRsvOrderTask::getDelFlag, NOT_DELETED);
        return taskMapper.update(task, wrapper);
    }

    @Override
    public FeRsvOrderTask selectPendingTask(Long orderId, Long assigneeId, String taskType) {
        LambdaQueryWrapper<FeRsvOrderTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderTask::getOrderId, orderId)
            .eq(FeRsvOrderTask::getAssigneeId, assigneeId)
            .eq(FeRsvOrderTask::getTaskType, taskType)
            .eq(FeRsvOrderTask::getStatus, DISPATCH_PENDING)
            .eq(FeRsvOrderTask::getDelFlag, NOT_DELETED)
            .last("LIMIT 1");
        return taskMapper.selectOne(wrapper);
    }

    @Override
    public FeRsvOrderTask selectTaskById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvOrderTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderTask::getId, id)
            .eq(FeRsvOrderTask::getDelFlag, NOT_DELETED)
            .last("LIMIT 1");
        return taskMapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvOrderTask> listTaskByAssignee(Long assigneeId, List<String> statuses) {
        LambdaQueryWrapper<FeRsvOrderTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderTask::getAssigneeId, assigneeId)
            .eq(FeRsvOrderTask::getDelFlag, NOT_DELETED)
            .in(statuses != null && !statuses.isEmpty(), FeRsvOrderTask::getStatus, statuses)
            .orderByAsc(FeRsvOrderTask::getDueTime);
        return taskMapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvOrderTask> listTaskByOrder(Long orderId, List<String> statuses) {
        LambdaQueryWrapper<FeRsvOrderTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderTask::getOrderId, orderId)
            .eq(FeRsvOrderTask::getDelFlag, NOT_DELETED)
            .in(statuses != null && !statuses.isEmpty(), FeRsvOrderTask::getStatus, statuses)
            .orderByAsc(FeRsvOrderTask::getDueTime);
        return taskMapper.selectList(wrapper);
    }

    @Override
    public int insertGrabPool(FeRsvGrabPool pool) {
        return grabPoolMapper.insert(pool);
    }

    @Override
    public int claimGrabPool(Long orderId, Long userId, int expectVersion) {
        LambdaUpdateWrapper<FeRsvGrabPool> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvGrabPool::getOrderId, orderId)
            .eq(FeRsvGrabPool::getStatus, POOL_IN)
            .eq(FeRsvGrabPool::getVersion, expectVersion)
            .eq(FeRsvGrabPool::getDelFlag, NOT_DELETED)
            .set(FeRsvGrabPool::getClaimedBy, userId)
            .set(FeRsvGrabPool::getClaimedTime, LocalDateTime.now())
            .set(FeRsvGrabPool::getStatus, POOL_CLAIMED)
            .set(FeRsvGrabPool::getVersion, expectVersion + 1)
            .set(FeRsvGrabPool::getUpdateTime, LocalDateTime.now());
        return grabPoolMapper.update(null, wrapper);
    }

    @Override
    public FeRsvGrabPool selectGrabPool(Long orderId) {
        LambdaQueryWrapper<FeRsvGrabPool> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvGrabPool::getOrderId, orderId)
            .eq(FeRsvGrabPool::getDelFlag, NOT_DELETED)
            .last("LIMIT 1");
        return grabPoolMapper.selectOne(wrapper);
    }

    @Override
    public int updateGrabPool(FeRsvGrabPool pool) {
        LambdaUpdateWrapper<FeRsvGrabPool> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvGrabPool::getId, pool.getId()).eq(FeRsvGrabPool::getDelFlag, NOT_DELETED);
        return grabPoolMapper.update(pool, wrapper);
    }

    @Override
    public List<FeRsvGrabPool> listInPool(LocalDateTime deadline, int limit) {
        LambdaQueryWrapper<FeRsvGrabPool> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvGrabPool::getStatus, POOL_IN)
            .eq(FeRsvGrabPool::getDelFlag, NOT_DELETED)
            .le(FeRsvGrabPool::getGrabDeadline, deadline)
            .last("LIMIT " + Math.min(limit <= 0 ? 200 : limit, 500));
        return grabPoolMapper.selectList(wrapper);
    }
}

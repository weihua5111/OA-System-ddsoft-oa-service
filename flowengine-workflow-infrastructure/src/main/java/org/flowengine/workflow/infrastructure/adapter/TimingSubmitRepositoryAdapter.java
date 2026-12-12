package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.TimingSubmit;
import org.flowengine.workflow.domain.repository.TimingSubmitRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitPO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 定时提交仓储适配器（DDD Infrastructure 层）。
 *
 * <p>AD-002 第十批（TimingSubmitApplicationService/TimingSubmitTask 注入端口化）新增：
 * 薄委托 {@link TimingSubmitMapper}，Wrapper 拼装逐字搬移迁移前应用层直拼，
 * 领域模型 {@link TimingSubmit} 与 {@link TimingSubmitPO} 手写逐字段互转（18 字段对称）。
 * 不使用反射/BeanUtils，不吞异常，不改返回值语义。
 */
@Component
@RequiredArgsConstructor
public class TimingSubmitRepositoryAdapter implements TimingSubmitRepository {

    private final TimingSubmitMapper timingSubmitMapper;

    /**
     * {@inheritDoc}
     * <p>Wrapper 逐字搬移迁移前 init 的拼装：status='executing' + del_flag=0，均无条件追加。
     */
    @Override
    public List<TimingSubmit> findExecuting() {
        LambdaQueryWrapper<TimingSubmitPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TimingSubmitPO::getStatus, "executing")
                .eq(TimingSubmitPO::getDelFlag, 0);
        return toDomainList(timingSubmitMapper.selectList(wrapper));
    }

    /** {@inheritDoc} 全字段转 PO 后原样转交 MP updateById（仅更新非 null 列），影响行数不做加工。 */
    @Override
    public int updateById(TimingSubmit row) {
        return timingSubmitMapper.updateById(toPO(row));
    }

    /** {@inheritDoc} 两参原样转交自定义 SQL，返回值不做加工。 */
    @Override
    public int countPendingByTaskIdAndLoginName(String taskId, String loginName) {
        return timingSubmitMapper.countPendingByTaskIdAndLoginName(taskId, loginName);
    }

    /**
     * {@inheritDoc} 全字段转 PO 后原样转交 MP insert；
     * 主键回写入参领域对象（迁移前调用方 insert 后读 getId() 组装响应/日志）。
     */
    @Override
    public int insert(TimingSubmit row) {
        TimingSubmitPO po = toPO(row);
        int affected = timingSubmitMapper.insert(po);
        row.setId(po.getId());
        return affected;
    }

    /** {@inheritDoc} 单参原样转交，未命中返回 null（与迁移前 PO==null 判断逐字等价）。 */
    @Override
    public TimingSubmit findById(String id) {
        return toDomain(timingSubmitMapper.selectById(id));
    }

    /** {@inheritDoc} 两参原样转交 CAS 自定义 SQL，命中行数不做加工。 */
    @Override
    public int casPendingToExecuting(String id, LocalDateTime now) {
        return timingSubmitMapper.casPendingToExecuting(id, now);
    }

    /** {@inheritDoc} 四参原样转交（userId/status/limit/offset 顺序逐字一致），逐行转领域模型。 */
    @Override
    public List<TimingSubmit> findByUserId(String userId, String status, int limit, int offset) {
        return toDomainList(timingSubmitMapper.selectByUserId(userId, status, limit, offset));
    }

    /** {@inheritDoc} 两参原样转交自定义 SQL，逐行转领域模型。 */
    @Override
    public List<TimingSubmit> findByTaskIdAndLoginName(String taskId, String loginName) {
        return toDomainList(timingSubmitMapper.selectByTaskIdAndLoginName(taskId, loginName));
    }

    /**
     * {@inheritDoc}
     * <p>Wrapper 逐字搬移迁移前 getStatistics 的拼装：status=? + del_flag=0，均无条件追加。
     */
    @Override
    public long countByStatus(String status) {
        LambdaQueryWrapper<TimingSubmitPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TimingSubmitPO::getStatus, status)
                .eq(TimingSubmitPO::getDelFlag, 0);
        return timingSubmitMapper.selectCount(wrapper);
    }

    /**
     * {@inheritDoc}
     * <p>Wrapper 逐字搬移迁移前 cancelAllUserTimingSubmits 的拼装：
     * user_id + task_id + status='pending' + del_flag=0，四条件均无条件追加。
     */
    @Override
    public List<TimingSubmit> findPendingByUserIdAndTaskId(String userId, String taskId) {
        LambdaQueryWrapper<TimingSubmitPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TimingSubmitPO::getUserId, userId)
                .eq(TimingSubmitPO::getTaskId, taskId)
                .eq(TimingSubmitPO::getStatus, "pending")
                .eq(TimingSubmitPO::getDelFlag, 0);
        return toDomainList(timingSubmitMapper.selectList(wrapper));
    }

    /** {@inheritDoc} 两参原样转交自定义 SQL；Mapper 返回 null 时原样返回 null（调用方自行判空）。 */
    @Override
    public List<TimingSubmit> findPendingSubmits(LocalDateTime now, int limit) {
        List<TimingSubmitPO> poList = timingSubmitMapper.selectPendingSubmits(now, limit);
        if (poList == null) {
            return null;
        }
        return poList.stream().map(TimingSubmitRepositoryAdapter::toDomain).collect(Collectors.toList());
    }

    /** {@inheritDoc} 三参原样转交 CAS 自定义 SQL，命中行数不做加工。 */
    @Override
    public int casExecutingToFailed(String id, LocalDateTime now, String failReason) {
        return timingSubmitMapper.casExecutingToFailed(id, now, failReason);
    }

    /**
     * 领域模型转持久化对象（手写逐字段，禁反射/BeanUtils；18 字段与 toDomain 互为镜像，
     * 含 updateTime，不得漏映射——整行读改写路径漏一列即改行为）。
     */
    private static TimingSubmitPO toPO(TimingSubmit row) {
        if (row == null) {
            return null;
        }
        TimingSubmitPO po = new TimingSubmitPO();
        po.setId(row.getId());
        po.setInstId(row.getInstId());
        po.setTaskId(row.getTaskId());
        po.setStepId(row.getStepId());
        po.setProcId(row.getProcId());
        po.setUserId(row.getUserId());
        po.setLoginName(row.getLoginName());
        po.setOpinion(row.getOpinion());
        po.setResult(row.getResult());
        po.setSubmitTime(row.getSubmitTime());
        po.setStatus(row.getStatus());
        po.setExecuteTime(row.getExecuteTime());
        po.setFailReason(row.getFailReason());
        po.setRetryCount(row.getRetryCount());
        po.setCreateTime(row.getCreateTime());
        po.setUpdateTime(row.getUpdateTime());
        po.setTenantId(row.getTenantId());
        po.setDelFlag(row.getDelFlag());
        return po;
    }

    /**
     * PO 列表转领域模型列表（Mapper 返回 null 时返回空列表，与既有适配器先例同口径）。
     */
    private static List<TimingSubmit> toDomainList(List<TimingSubmitPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream().map(TimingSubmitRepositoryAdapter::toDomain).collect(Collectors.toList());
    }

    /**
     * 持久化对象转领域模型（手写逐字段，禁反射/BeanUtils）。
     */
    private static TimingSubmit toDomain(TimingSubmitPO po) {
        if (po == null) {
            return null;
        }
        return TimingSubmit.builder()
                .id(po.getId())
                .instId(po.getInstId())
                .taskId(po.getTaskId())
                .stepId(po.getStepId())
                .procId(po.getProcId())
                .userId(po.getUserId())
                .loginName(po.getLoginName())
                .opinion(po.getOpinion())
                .result(po.getResult())
                .submitTime(po.getSubmitTime())
                .status(po.getStatus())
                .executeTime(po.getExecuteTime())
                .failReason(po.getFailReason())
                .retryCount(po.getRetryCount())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .tenantId(po.getTenantId())
                .delFlag(po.getDelFlag())
                .build();
    }
}
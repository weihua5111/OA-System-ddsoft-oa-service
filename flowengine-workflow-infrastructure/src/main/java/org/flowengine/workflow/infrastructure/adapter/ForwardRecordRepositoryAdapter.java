package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.ForwardRecord;
import org.flowengine.workflow.domain.repository.ForwardRecordRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ForwardRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ForwardRecordPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * {@link ForwardRecordRepository} 的 infrastructure 实现。
 *
 * <p>通过 {@link ForwardRecordMapper} 操作 {@code fe_wf_forward_record} 表。
 *
 * <p><b>薄委托 + 逐字段互转</b>：SQL 过滤条件与排序一字不加不减——
 * {@code del_flag = 0} 与 {@code ORDER BY forward_time DESC} 全部留在 Mapper 里。
 * PO ↔ 领域模型的转换全部手写逐字段完成，<b>不用反射 / BeanUtils</b>，
 * 避免新增字段时静默漏拷贝。
 *
 * <p><b>JSON 契约</b>：{@link ForwardRecord} 会被 API 层直接序列化返回前端，
 * 其字段名 / 顺序 / 类型与 {@link ForwardRecordPO} 严格对齐，转换不做任何重命名或裁剪。
 *
 * <p>刻意不加 {@code @Primary}：本端口目前只有这一个实现，不需要用 @Primary 掩盖未来的多实现冲突。
 * 也不吞异常：Mapper 抛什么就往上抛什么。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class ForwardRecordRepositoryAdapter implements ForwardRecordRepository {

    private final ForwardRecordMapper forwardRecordMapper;

    @Override
    public List<ForwardRecord> getForwardRecords(String instId) {
        return convertToDomainList(forwardRecordMapper.selectByInstId(instId));
    }

    @Override
    public List<ForwardRecord> getForwardRecordsByTaskId(String taskId) {
        return convertToDomainList(forwardRecordMapper.selectByTaskId(taskId));
    }

    @Override
    public List<ForwardRecord> getForwardRecordsAsOriginal(String userId) {
        return convertToDomainList(forwardRecordMapper.selectByFromUserId(userId));
    }

    @Override
    public List<ForwardRecord> getPendingForwardTasks(String userId) {
        return convertToDomainList(forwardRecordMapper.selectPendingByToUserId(userId));
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射 / BeanUtils，避免静默漏字段）
     */
    private static ForwardRecord convertToDomain(ForwardRecordPO po) {
        if (po == null) {
            return null;
        }
        ForwardRecord domain = new ForwardRecord();
        domain.setId(po.getId());
        domain.setForwardRecordId(po.getForwardRecordId());
        domain.setInstId(po.getInstId());
        domain.setProcKey(po.getProcKey());
        domain.setStepId(po.getStepId());
        domain.setStepName(po.getStepName());
        domain.setTaskId(po.getTaskId());
        domain.setFromUserId(po.getFromUserId());
        domain.setFromUserName(po.getFromUserName());
        domain.setFromDeptName(po.getFromDeptName());
        domain.setToUserId(po.getToUserId());
        domain.setToUserName(po.getToUserName());
        domain.setToDeptName(po.getToDeptName());
        domain.setForwardUserId(po.getForwardUserId());
        domain.setForwardUserName(po.getForwardUserName());
        domain.setForwardTime(po.getForwardTime());
        domain.setForwardOpinion(po.getForwardOpinion());
        domain.setForwardStatus(po.getForwardStatus());
        domain.setHandleTime(po.getHandleTime());
        domain.setHandleResult(po.getHandleResult());
        domain.setKeepOriginalPermission(po.getKeepOriginalPermission());
        domain.setOriginalCanHandle(po.getOriginalCanHandle());
        domain.setNewTaskId(po.getNewTaskId());
        domain.setForwardLevel(po.getForwardLevel());
        domain.setParentForwardId(po.getParentForwardId());
        domain.setVariablesSnapshot(po.getVariablesSnapshot());
        domain.setNotifyStatus(po.getNotifyStatus());
        domain.setRemark(po.getRemark());
        domain.setDelFlag(po.getDelFlag());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    private static List<ForwardRecord> convertToDomainList(List<ForwardRecordPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(ForwardRecordRepositoryAdapter::convertToDomain)
                .collect(Collectors.toList());
    }
}
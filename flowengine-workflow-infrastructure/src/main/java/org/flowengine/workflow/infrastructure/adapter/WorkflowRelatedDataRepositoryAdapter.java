package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.WorkflowRelatedData;
import org.flowengine.workflow.domain.repository.WorkflowRelatedDataRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowRelatedDataMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowRelatedDataPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 关联数据仓储适配器实现
 * <p>
 * 通过 {@link WorkflowRelatedDataMapper} 操作 fe_workflow_related_data 表，只做 PO 与领域模型逐字段互转，
 * SQL 过滤条件一字不加不减（del_flag 可见性等全部留在 Mapper）。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class WorkflowRelatedDataRepositoryAdapter implements WorkflowRelatedDataRepository {

    private final WorkflowRelatedDataMapper workflowRelatedDataMapper;

    @Override
    public List<WorkflowRelatedData> findByInstId(String instId) {
        return toDomainList(workflowRelatedDataMapper.selectByInstId(instId));
    }

    @Override
    public List<WorkflowRelatedData> findByInstIdAndStepId(String instId, String stepId) {
        return toDomainList(workflowRelatedDataMapper.selectByInstIdAndStepId(instId, stepId));
    }

    @Override
    public List<WorkflowRelatedData> findByInstIdAndDataType(String instId, String dataType) {
        return toDomainList(workflowRelatedDataMapper.selectByInstIdAndType(instId, dataType));
    }

    @Override
    public WorkflowRelatedData findById(Long id) {
        return toDomain(workflowRelatedDataMapper.selectById(id));
    }

    @Override
    public WorkflowRelatedData insert(WorkflowRelatedData data) {
        WorkflowRelatedDataPO po = toPO(data);
        workflowRelatedDataMapper.insert(po);
        // MP ASSIGN_ID 会把生成的主键回填到 po 上，转回领域模型带回 id
        return toDomain(po);
    }

    @Override
    public int update(WorkflowRelatedData data) {
        return workflowRelatedDataMapper.updateById(toPO(data));
    }

    @Override
    public int deleteById(Long id) {
        return workflowRelatedDataMapper.deleteById(id);
    }

    /**
     * PO 列表转领域模型列表。
     */
    private List<WorkflowRelatedData> toDomainList(List<WorkflowRelatedDataPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 持久化模型转领域模型（逐字段手写，禁反射/BeanUtils）。
     */
    private WorkflowRelatedData toDomain(WorkflowRelatedDataPO po) {
        if (po == null) {
            return null;
        }
        return WorkflowRelatedData.builder()
                .id(po.getId())
                .instId(po.getInstId())
                .stepId(po.getStepId())
                .dataType(po.getDataType())
                .dataKey(po.getDataKey())
                .dataValue(po.getDataValue())
                .createUser(po.getCreateUser())
                .createTime(po.getCreateTime())
                .build();
    }

    /**
     * 领域模型转持久化模型（逐字段手写，禁反射/BeanUtils）。
     */
    private WorkflowRelatedDataPO toPO(WorkflowRelatedData data) {
        if (data == null) {
            return null;
        }
        WorkflowRelatedDataPO po = new WorkflowRelatedDataPO();
        po.setId(data.getId());
        po.setInstId(data.getInstId());
        po.setStepId(data.getStepId());
        po.setDataType(data.getDataType());
        po.setDataKey(data.getDataKey());
        po.setDataValue(data.getDataValue());
        po.setCreateUser(data.getCreateUser());
        po.setCreateTime(data.getCreateTime());
        return po;
    }
}

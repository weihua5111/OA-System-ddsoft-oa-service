package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.FlowLedgerConfig;
import org.flowengine.workflow.domain.repository.FlowLedgerConfigRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.FlowLedgerConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.FlowLedgerConfigPO;
import org.springframework.stereotype.Component;

/**
 * 台账配置仓储适配器（DDD Infrastructure 层）
 * <p>
 * 将 FlowLedgerConfigPO 转换为领域模型 FlowLedgerConfig，
 * 通过 FlowLedgerConfigMapper 操作 fe_wf_ledger_config 表。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class FlowLedgerConfigRepositoryAdapter implements FlowLedgerConfigRepository {

    private final FlowLedgerConfigMapper flowLedgerConfigMapper;

    @Override
    public FlowLedgerConfig selectByFlowId(String flowId) {
        return toDomain(flowLedgerConfigMapper.selectByFlowId(flowId));
    }

    /**
     * 持久化对象转领域模型（逐字段，禁反射/BeanUtils）。
     */
    private static FlowLedgerConfig toDomain(FlowLedgerConfigPO po) {
        if (po == null) {
            return null;
        }
        return FlowLedgerConfig.builder()
                .id(po.getId())
                .configId(po.getConfigId())
                .flowId(po.getFlowId())
                .flowName(po.getFlowName())
                .name(po.getName())
                .dataSourceType(po.getDataSourceType())
                .dataSource(po.getDataSource())
                .fieldMapping(po.getFieldMapping())
                .url(po.getUrl())
                .ledgerUrl(po.getLedgerUrl())
                .enabled(po.getEnabled())
                .pageSize(po.getPageSize())
                .viewAllUsers(po.getViewAllUsers())
                .exportAllUsers(po.getExportAllUsers())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .build();
    }
}

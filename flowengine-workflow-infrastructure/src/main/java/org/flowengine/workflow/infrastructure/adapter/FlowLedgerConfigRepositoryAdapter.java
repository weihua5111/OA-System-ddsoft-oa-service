package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.FlowLedgerConfig;
import org.flowengine.workflow.domain.repository.FlowLedgerConfigRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.FlowLedgerConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.FlowLedgerConfigPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 台账配置仓储适配器（DDD Infrastructure 层）
 * <p>
 * 将 FlowLedgerConfigPO 转换为领域模型 FlowLedgerConfig，
 * 通过 FlowLedgerConfigMapper 操作 fe_wf_ledger_config 表。
 *
 */
@Component
@RequiredArgsConstructor
public class FlowLedgerConfigRepositoryAdapter implements FlowLedgerConfigRepository {

    private final FlowLedgerConfigMapper flowLedgerConfigMapper;

    @Override
    public FlowLedgerConfig selectByFlowId(String flowId, Integer procVersion) {
        return toDomain(flowLedgerConfigMapper.selectByFlowId(flowId, procVersion));
    }

    /**
     * 按 configId 查询（ 第 6 批：等价转发 selectByConfigId 的 XML SQL）。
     */
    @Override
    public FlowLedgerConfig findByConfigId(String configId) {
        return toDomain(flowLedgerConfigMapper.selectByConfigId(configId));
    }

    /**
     * 按 flowId 查询列表（ 第 6 批：等价转发 selectByFlowIdList 的 XML SQL）。
     */
    @Override
    public List<FlowLedgerConfig> findByFlowIdList(String flowId) {
        List<FlowLedgerConfigPO> poList = flowLedgerConfigMapper.selectByFlowIdList(flowId);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(FlowLedgerConfigRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 按 URL 查询（ 第 6 批：等价转发 selectByUrl 的 XML SQL，WHERE 落ledger_url 列）。
     */
    @Override
    public FlowLedgerConfig findByUrl(String url) {
        return toDomain(flowLedgerConfigMapper.selectByUrl(url));
    }

    /**
     * 新增（ 第 6 批：等价转发 insertConfig 的 XML SQL）。
     */
    @Override
    public int insert(FlowLedgerConfig config) {
        return flowLedgerConfigMapper.insertConfig(toPO(config));
    }

    /**
     * 按 configId 更新（ 第 6 批：等价转发 updateConfig 的 XML SQL）。
     */
    @Override
    public int update(FlowLedgerConfig config) {
        return flowLedgerConfigMapper.updateConfig(toPO(config));
    }

    /**
     * 按 configId 物理删除（ 第 6 批：等价转发 deleteByConfigId 的 DELETE SQL）。
     */
    @Override
    public int deleteByConfigId(String configId) {
        return flowLedgerConfigMapper.deleteByConfigId(configId);
    }

    /**
     * 领域模型转持久化模型（逐字段，禁反射/BeanUtils）。
     */
    private static FlowLedgerConfigPO toPO(FlowLedgerConfig domain) {
        if (domain == null) {
            return null;
        }
        FlowLedgerConfigPO po = new FlowLedgerConfigPO();
        po.setId(domain.getId());
        po.setConfigId(domain.getConfigId());
        po.setFlowId(domain.getFlowId());
        po.setProcVersion(domain.getProcVersion());
        po.setFlowName(domain.getFlowName());
        po.setName(domain.getName());
        po.setDataSourceType(domain.getDataSourceType());
        po.setDataSource(domain.getDataSource());
        po.setFieldMapping(domain.getFieldMapping());
        po.setUrl(domain.getUrl());
        po.setLedgerUrl(domain.getLedgerUrl());
        po.setEnabled(domain.getEnabled());
        po.setPageSize(domain.getPageSize());
        po.setViewAllUsers(domain.getViewAllUsers());
        po.setExportAllUsers(domain.getExportAllUsers());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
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
                .procVersion(po.getProcVersion())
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
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByFlowId(String flowId) {
        return flowLedgerConfigMapper.deleteByFlowId(flowId);
    }
}

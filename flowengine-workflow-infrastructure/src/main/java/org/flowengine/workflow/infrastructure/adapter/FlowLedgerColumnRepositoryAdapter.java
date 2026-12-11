package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.FlowLedgerColumn;
import org.flowengine.workflow.domain.repository.FlowLedgerColumnRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.FlowLedgerColumnMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.FlowLedgerColumnPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 台账列定义仓储适配器（DDD Infrastructure 层）
 * <p>
 * 通过 {@link FlowLedgerColumnMapper} 操作 fe_wf_ledger_column 表，
 * 只做 PO 与领域模型逐字段互转（手写，禁反射/BeanUtils），SQL 过滤条件一字不加不减。
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 */
@Component
@RequiredArgsConstructor
public class FlowLedgerColumnRepositoryAdapter implements FlowLedgerColumnRepository {

    private final FlowLedgerColumnMapper columnMapper;

    @Override
    public List<FlowLedgerColumn> findByFormId(String formId) {
        return toDomainList(columnMapper.selectByFormId(formId));
    }

    @Override
    public List<FlowLedgerColumn> findByFormIdAndVersion(String formId, String version) {
        return toDomainList(columnMapper.selectByFormIdAndVersion(formId, version));
    }

    /**
     * 按台账配置ID查询（ 第 6 批：等价转发 selectByConfigId 的 XML SQL）。
     */
    @Override
    public List<FlowLedgerColumn> findByConfigId(String configId) {
        return toDomainList(columnMapper.selectByConfigId(configId));
    }

    /**
     * 按台账配置ID批量查询（ 第 6 批：等价转发 selectByConfigIds 自定义 SQL）。
     */
    @Override
    public List<FlowLedgerColumn> findByConfigIds(List<String> configIds) {
        if (configIds == null || configIds.isEmpty()) {
            return List.of();
        }
        return toDomainList(columnMapper.selectByConfigIds(configIds));
    }

    /**
     * 批量新增（ 第 6 批：等价转发 batchInsert 的 XML SQL）。
     */
    @Override
    public int batchInsert(List<FlowLedgerColumn> columns) {
        if (columns == null || columns.isEmpty()) {
            return 0;
        }
        return columnMapper.batchInsert(columns.stream()
                .map(FlowLedgerColumnRepositoryAdapter::toPO)
                .collect(Collectors.toList()));
    }

    /**
     * 按台账配置ID物理删除（ 第 6 批：等价转发 deleteByConfigId 的 DELETE SQL）。
     */
    @Override
    public int deleteByConfigId(String configId) {
        return columnMapper.deleteByConfigId(configId);
    }

    private List<FlowLedgerColumn> toDomainList(List<FlowLedgerColumnPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(FlowLedgerColumnRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    private static FlowLedgerColumn toDomain(FlowLedgerColumnPO po) {
        if (po == null) {
            return null;
        }
        FlowLedgerColumn column = new FlowLedgerColumn();
        column.setId(po.getId());
        column.setColumnId(po.getColumnId());
        column.setConfigId(po.getConfigId());
        column.setFieldName(po.getFieldName());
        column.setColumnTitle(po.getColumnTitle());
        column.setColumnName(po.getColumnName());
        column.setColumnType(po.getColumnType());
        column.setColumnWidth(po.getColumnWidth());
        column.setAlign(po.getAlign());
        column.setIsRequired(po.getIsRequired());
        column.setSortable(po.getSortable());
        column.setSearchable(po.getSearchable());
        column.setFormatter(po.getFormatter());
        column.setSortNo(po.getSortNo());
        column.setDataSource(po.getDataSource());
        column.setSourceStepId(po.getSourceStepId());
        column.setSourceFormId(po.getSourceFormId());
        column.setSourceFormVersion(po.getSourceFormVersion());
        column.setSourceFieldId(po.getSourceFieldId());
        column.setDelFlag(po.getDelFlag());
        return column;
    }

    /**
     * 领域模型转持久化模型（逐字段，禁反射/BeanUtils）。
     */
    private static FlowLedgerColumnPO toPO(FlowLedgerColumn domain) {
        if (domain == null) {
            return null;
        }
        FlowLedgerColumnPO po = new FlowLedgerColumnPO();
        po.setId(domain.getId());
        po.setColumnId(domain.getColumnId());
        po.setConfigId(domain.getConfigId());
        po.setFieldName(domain.getFieldName());
        po.setColumnTitle(domain.getColumnTitle());
        po.setColumnName(domain.getColumnName());
        po.setColumnType(domain.getColumnType());
        po.setColumnWidth(domain.getColumnWidth());
        po.setAlign(domain.getAlign());
        po.setIsRequired(domain.getIsRequired());
        po.setSortable(domain.getSortable());
        po.setSearchable(domain.getSearchable());
        po.setFormatter(domain.getFormatter());
        po.setSortNo(domain.getSortNo());
        po.setDataSource(domain.getDataSource());
        po.setSourceStepId(domain.getSourceStepId());
        po.setSourceFormId(domain.getSourceFormId());
        po.setSourceFormVersion(domain.getSourceFormVersion());
        po.setSourceFieldId(domain.getSourceFieldId());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByFlowId(String flowId) {
        return columnMapper.deleteByFlowId(flowId);
    }
}

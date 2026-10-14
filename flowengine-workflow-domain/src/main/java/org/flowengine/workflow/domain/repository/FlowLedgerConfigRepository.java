package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.FlowLedgerConfig;

/**
 * 台账配置仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_ledger_config 表的读取操作，应用层通过此接口访问台账配置，不直接依赖 Mapper/PO。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface FlowLedgerConfigRepository {

    /**
     * 根据流程ID查询台账配置。
     * <p>
     * 等价替换原 {@code FlowLedgerConfigMapper.selectByFlowId} 自定义 SQL 原样转发。
     *
     * @param flowId 流程ID（= modelKey）
     * @return 台账配置，不存在时返回 null
     */
    FlowLedgerConfig selectByFlowId(String flowId);
}

package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.FlowLedgerConfig;

import java.util.List;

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

    /**
     * 按 configId 查询台账配置。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code FlowLedgerConfigMapper.selectByConfigId}
     * 的 XML SQL（{@code WHERE config_id = ? AND (del_flag = 0 OR del_flag IS NULL)}），逐字保留。
     *
     * @param configId 配置ID
     * @return 台账配置，不存在时返回 null
     */
    FlowLedgerConfig findByConfigId(String configId);

    /**
     * 按 flowId 查询台账配置列表。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code FlowLedgerConfigMapper.selectByFlowIdList}
     * 的 XML SQL（{@code WHERE flow_id = ? AND (del_flag = 0 OR del_flag IS NULL)}），
     * 与单条版 {@link #selectByFlowId(String)} 的差异是无 {@code LIMIT 1}。
     *
     * @param flowId 流程ID（= modelKey）
     * @return 台账配置列表；未命中返回空列表
     */
    List<FlowLedgerConfig> findByFlowIdList(String flowId);

    /**
     * 按台账页面 URL 查询台账配置。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code FlowLedgerConfigMapper.selectByUrl}
     * 的 XML SQL。注意其 WHERE 落在 {@code ledger_url} 列上（不是 {@code url} 列），
     * 属Mapper 既有口径，此处原样转发不"顺手"修正。
     *
     * @param url 台账页面URL（实际匹配 ledger_url 列）
     * @return 台账配置，不存在时返回 null
     */
    FlowLedgerConfig findByUrl(String url);

    /**
     * 新增台账配置。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code FlowLedgerConfigMapper.insertConfig} 的 XML SQL。
     * <b>存量缺陷（不在本次迁移中修复）</b>：该 INSERT 的列清单里没有 {@code id}，
     * 因此落库行的 {@code id} 为数据库默认值；且 {@code del_flag} 在 VALUES 中被硬编码为 0，
     * 忽略传入值。两者均为 Mapper 既有口径，此处原样转发。
     *
     * @param config 待写入的台账配置
     * @return 受影响行数
     */
    int insert(FlowLedgerConfig config);

    /**
     * 按 configId 更新台账配置。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code FlowLedgerConfigMapper.updateConfig} 的 XML SQL，
     * 更新列清单与 {@code WHERE config_id = ?} 逐字保留（不含 del_flag / create_time）。
     *
     * @param config 待更新的台账配置（按 config_id 定位）
     * @return 受影响行数
     */
    int update(FlowLedgerConfig config);

    /**
     * 按 configId 物理删除台账配置。
     * <p>
     * 20261014-A0-2 第 6 批：等价转发 {@code FlowLedgerConfigMapper.deleteByConfigId} 的
     * {@code DELETE} SQL——物理删除，不带 del_flag 条件。
     *
     * @param configId 配置ID
     * @return 受影响行数
     */
    int deleteByConfigId(String configId);
}

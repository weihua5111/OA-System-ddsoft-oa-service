package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.FlowLedgerConfig;

import java.util.List;

/**
 * 台账配置仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_ledger_config 表的读取操作，应用层通过此接口访问台账配置，不直接依赖 Mapper/PO。
 *
 */
public interface FlowLedgerConfigRepository {

    /**
     * 无版本上下文时回落的默认版本号。
     * <p>
     * 2026-10-16：台账配置改为按 (flow_id, proc_version) 唯一，存量调用方
     * （如 {@code FlowLedgerDataService#getConfigByLedgerUrl}）手上只有 flowId，
     * 只能固定落到 V1，否则会退回"随机 LIMIT 1"的旧行为。
     */
    int DEFAULT_PROC_VERSION = 1;

    /**
     * 根据流程ID + 流程版本号查询台账配置。
     * <p>
     * 2026-10-16：由 {@code selectByFlowId(String)} 升级为版本维度定位。
     * 原实现 {@code WHERE flow_id = ? LIMIT 1} 不带 ORDER BY，一个流程的多个
     * 版本共存后命中的行不确定，且保存时会带着别的版本的 configId 覆盖他版本的数据。
     * 现改为 {@code WHERE flow_id = ? AND proc_version = ?}，配合
     * {@code uk_ledger_config_flow_version} 唯一约束，同一版本最多一行。
     *
     * @param flowId      流程ID（= modelKey）
     * @param procVersion 流程版本号，必须 ≥ 1
     * @return 台账配置，不存在时返回 null
     */
    FlowLedgerConfig selectByFlowId(String flowId, Integer procVersion);

    /**
     * 根据流程ID查询台账配置（无版本上下文，等价固定查 V1）。
     * <p>
     * 2026-10-16：保留仅为向后兼容——委托给
     * {@link #selectByFlowId(String, Integer)} 并固定 {@value #DEFAULT_PROC_VERSION}，
     * 使尚未改造的调用方继续编译通过且结果确定（不再是不带 ORDER BY 的随机行）。
     * 新代码一律调用带 procVersion 的重载。
     *
     * @param flowId 流程ID（= modelKey）
     * @return 台账配置，不存在时返回 null
     * @deprecated 请改用 {@link #selectByFlowId(String, Integer)} 显式传版本号
     */
    @Deprecated
    default FlowLedgerConfig selectByFlowId(String flowId) {
        return selectByFlowId(flowId, DEFAULT_PROC_VERSION);
    }

    /**
     * 按 configId 查询台账配置。
     * <p>
     * 2 第 6 批：等价转发 {@code FlowLedgerConfigMapper.selectByConfigId}
     * 的 XML SQL（{@code WHERE config_id = ? AND (del_flag = 0 OR del_flag IS NULL)}），逐字保留。
     *
     * @param configId 配置ID
     * @return 台账配置，不存在时返回 null
     */
    FlowLedgerConfig findByConfigId(String configId);

    /**
     * 按 flowId 查询台账配置列表。
     * <p>
     * 2 第 6 批：等价转发 {@code FlowLedgerConfigMapper.selectByFlowIdList}
     * 的 XML SQL（{@code WHERE flow_id = ? AND (del_flag = 0 OR del_flag IS NULL)}），
     * 与单条版 {@link #selectByFlowId(String, Integer)} 的差异是无 {@code LIMIT 1}。
     * <p>
     * 2026-10-16：不加版本条件——一个流程的各版本配置本就是并列关系，
     * 列表接口需要一次拿全；调用方按返回项的 {@code procVersion} 区分版本。
     *
     * @param flowId 流程ID（= modelKey）
     * @return 台账配置列表；未命中返回空列表
     */
    List<FlowLedgerConfig> findByFlowIdList(String flowId);

    /**
     * 按台账页面 URL 查询台账配置。
     * <p>
     * 2 第 6 批：等价转发 {@code FlowLedgerConfigMapper.selectByUrl}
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
     * 2 第 6 批：等价转发 {@code FlowLedgerConfigMapper.insertConfig} 的 XML SQL。
     * <b>存量缺陷（不在本次迁移中修复）</b>：该 INSERT 的列清单里没有 {@code id}，
     * 因此落库行的 {@code id} 为数据库默认值；且 {@code del_flag} 在 VALUES 中被硬编码为 0，
     * 忽略传入值。两者均为 Mapper 既有口径，此处原样转发。
     * <p>
     * 2026-10-16：INSERT 已带上 {@code proc_version}，行按
     * {@code (flow_id, proc_version)} 唯一；传入的 {@code config.procVersion} 为空时
     * 由数据库 {@code DEFAULT 1} 兜底。
     *
     * @param config 待写入的台账配置
     * @return 受影响行数
     */
    int insert(FlowLedgerConfig config);

    /**
     * 按 configId 更新台账配置。
     * <p>
     * 2 第 6 批：等价转发 {@code FlowLedgerConfigMapper.updateConfig} 的 XML SQL，
     * 更新列清单与 {@code WHERE config_id = ?} 逐字保留（不含 del_flag / create_time）。
     *
     * @param config 待更新的台账配置（按 config_id 定位）
     * @return 受影响行数
     */
    int update(FlowLedgerConfig config);

    /**
     * 按 configId 物理删除台账配置。
     * <p>
     * 2 第 6 批：等价转发 {@code FlowLedgerConfigMapper.deleteByConfigId} 的
     * {@code DELETE} SQL——物理删除，不带 del_flag 条件。
     *
     * @param configId 配置ID
     * @return 受影响行数
     */
    int deleteByConfigId(String configId);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按 flowId（=modelKey）删除台账配置（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code flowLedgerConfigMapper.deleteByFlowId} 直连。
     */
    int deleteByFlowId(String flowId);
}

package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.FlowLedgerColumn;

import java.util.List;

/**
 * 台账列定义仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_ledger_column 表的读取，应用层通过此接口取列定义做表单字段渲染与数据校验，
 * 不直接依赖 Mapper/PO。
 * <p>
 * 与 {@link FlowLedgerConfigRepository} 拆成两个端口的原因同 ProcessDefinitionQueryRepository：
 * 前者落 fe_wf_ledger_config（一份台账配置），本端口落 fe_wf_ledger_column（该配置下的列定义），
 * 两张表混在一个接口里会让调用方误以为同源。
 * <p>
 * 新增查询方法时，SQL 的过滤条件必须与迁移前的调用点逐字一致，不得"顺手"追加条件。
 *
 */
public interface FlowLedgerColumnRepository {

    /**
     * 按表单ID查询列定义（排序号升序）。
     * <p>
     * 2 第 6 批：等价转发 {@code FlowLedgerColumnMapper.selectByFormId} 自定义 SQL，
     * 条件 {@code config_id = ? AND (del_flag = 0 OR del_flag IS NULL)} 与
     * {@code ORDER BY sort_no ASC} 逐字保留。
     *
     * @param formId 表单ID（= config_id 列）
     * @return 列定义列表；未命中返回空列表
     */
    List<FlowLedgerColumn> findByFormId(String formId);

    /**
     * 按表单ID + 版本查询列定义（排序号升序）。
     * <p>
     * 2 第 6 批：等价转发 {@code FlowLedgerColumnMapper.selectByFormIdAndVersion} 自定义 SQL。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：该 Mapper 方法的 SQL 与无版本版逐字相同，
     * {@code version} 入参既未进 WHERE 也未进 SQL 文本，属既有实现的口径，本次原样转发不做修正。
     *
     * @param formId  表单ID（= config_id 列）
     * @param version 版本号（当前 Mapper 未使用）
     * @return 列定义列表；未命中返回空列表
     */
    List<FlowLedgerColumn> findByFormIdAndVersion(String formId, String version);

    /**
     * 按台账配置ID查询列定义（排序号升序）。
     * <p>
     * 2 第 6 批：等价转发 {@code FlowLedgerColumnMapper.selectByConfigId} 的 XML SQL，
     * 条件 {@code config_id = ? AND (del_flag = 0 OR del_flag IS NULL)} 与
     * {@code ORDER BY sort_no ASC} 逐字保留。
     *
     * @param configId 台账配置ID
     * @return 列定义列表；未命中返回空列表
     */
    List<FlowLedgerColumn> findByConfigId(String configId);

    /**
     * 按台账配置ID批量查询列定义。
     * <p>
     * 2 第 6 批：等价转发 {@code FlowLedgerColumnMapper.selectByConfigIds} 自定义 SQL，
     * {@code ORDER BY config_id, sort_no ASC} 逐字保留。
     * <p>
     * <b>调用方契约</b>：{@code IN} 列表长度随台账配置条数增长，调用方必须自行分批
     * （见 application 层 BatchQueryUtil）；空列表不下发 SQL。
     *
     * @param configIds 台账配置ID列表，允许为 null 或空（此时返回空列表）
     * @return 列定义列表；未命中返回空列表
     */
    List<FlowLedgerColumn> findByConfigIds(List<String> configIds);

    /**
     * 批量新增列定义。
     * <p>
     * 2 第 6 批：等价转发 {@code FlowLedgerColumnMapper.batchInsert} 的 XML SQL。
     * <b>存量缺陷（不在本次迁移中修复）</b>：该 INSERT 的列清单里没有 {@code id}，
     * 且 {@code del_flag} 在 VALUES 中被硬编码为 0（忽略传入值），属Mapper 既有口径，
     * 此处原样转发以保持行为等价。
     *
     * @param columns 待写入的列定义列表
     * @return 受影响行数
     */
    int batchInsert(List<FlowLedgerColumn> columns);

    /**
     * 按台账配置ID 物理删除列定义。
     * <p>
     * 2 第 6 批：等价转发 {@code FlowLedgerColumnMapper.deleteByConfigId} 的
     * {@code DELETE} SQL——物理删除，不带 del_flag 条件。
     *
     * @param configId 台账配置ID
     * @return 受影响行数
     */
    int deleteByConfigId(String configId);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按 flowId（=modelKey）删除台账列配置（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code flowLedgerColumnMapper.deleteByFlowId} 直连。
     */
    int deleteByFlowId(String flowId);
}

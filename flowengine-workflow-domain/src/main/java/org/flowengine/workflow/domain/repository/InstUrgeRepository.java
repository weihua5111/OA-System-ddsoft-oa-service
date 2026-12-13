package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstUrge;

import java.util.List;

/**
 * 流程催办仓储接口（domain 端口，对应 fe_wf_inst_urge 表）。
 *
 * <p> 第 6 批新增：把 SendMsgApplicationService 对 infrastructure
 * InstUrgeMapper/InstUrgePO 的依赖收敛为领域语义，
 * 入参用领域模型 {@link InstUrge}。只放当前真正被调用的方法。
 *
 * <p>本表带 {@code @TableLogic} 逻辑删除，逻辑删除语义由 infrastructure 侧适配器决定。
 *
 */
public interface InstUrgeRepository {

    /**
     * 新增一条催办记录。
     * <p>等价替换原 {@code InstUrgeMapper.insert}：MyBatis-Plus BaseMapper 语义原样转发
     * （id 由 ASSIGN_ID 生成、仅插入非 null 字段），不追加任何默认值加工。
     *
     * @param urge 待写入的催办记录（id 允许为 null）
     * @return 受影响行数
     */
    int insert(InstUrge urge);

    /**
     * 按流程实例查询催办记录列表。
     *
     * <p> 第 7 批新增：ExternalUseLegacyController 的旧端 /use/getUrgeCount
     * 原先直连 {@code InstUrgeMapper.selectByInstId(instId).size()} 取条数。
     * 此处只提供列表查询，计数逻辑留在应用层 —— 避免为「查个数」在端口上
     * 再造一个语义虽小但需各自维护 SQL 的方法。
     *
     * @param instId 流程实例ID
     * @return 该实例下的催办记录（无记录时返回空列表，不返回 null）
     */
    List<InstUrge> findByInstId(String instId);

    /**
     * 统计某用户被催促次数。
     *
     * <p>AD-002 第十批新增：WorkflowUrgeApplicationService.countUserUrges 原先直连
     * {@code InstUrgeMapper.countByToUserId}，自定义 SQL 原样转发，返回值不做加工。
     *
     * @param userId 被催办人ID
     * @return 被催促次数
     */
    int countByToUserId(String userId);

    // ==================== AD-002 第十三批新增（ProcessOperationService 注入端口化） ====================

    /**
     * 按用户查询催办记录（兼容旧端「我的催办」列表）。
     *
     * <p>口径逐字沿用 {@code InstUrgeMapper#selectByUserId}（XML SQL 原样转发），
     * 第十三批：等价替换 ProcessOperationService.getMyUrge 的直连，端口不追加过滤/排序。
     *
     * @param userId 催办用户ID
     * @return 催办记录列表；Mapper 返回 null 时按既有 findByInstId 口径返回空列表
     */
    List<InstUrge> findByUserId(String userId);
}

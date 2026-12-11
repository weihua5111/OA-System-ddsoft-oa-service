package org.flowengine.workflow.domain.repository;

/**
 * 流程订阅（fe_wf_subscribe）仓储接口（domain 端口）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增：
 * 把彻底删除服务对 infrastructure WfSubscribeMapper 的依赖收敛为领域语义。
 * 按绞杀者范式<b>只放当前真正被调用的方法</b>。
 *
 * <p><b>与 {@link InstSubscribeRepository} 刻意分立</b>：后者对应
 * fe_wf_inst_subscribe 表（InstSubscribeMapper），与本端口的 fe_wf_subscribe
 * （WfSubscribeMapper）是两张不同的表，删除 SQL 不可互换。
 */
public interface WfSubscribeRepository {

    /**
     * 按流程实例 ID 物理删除订阅行（彻底删除专用）。
     *
     * <p>口径逐字沿用 {@code WfSubscribeMapper#deleteByInstId}
     * （DELETE FROM fe_wf_subscribe WHERE inst_id = ?），本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按流程 key 删除订阅（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code wfSubscribeMapper.deleteByProcKey} 直连。
     */
    int deleteByProcKey(String procKey);
}

package org.flowengine.workflow.domain.repository;

/**
 * 流程挂起记录（fe_wf_inst_hold_up）仓储接口（domain 端口）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增：
 * 把彻底删除服务对 infrastructure InstHoldUpMapper 的依赖收敛为领域语义。
 * 按绞杀者范式<b>只放当前真正被调用的方法</b>。
 */
public interface InstHoldUpRepository {

    /**
     * 按流程实例 ID 物理删除挂起记录行（彻底删除专用）。
     *
     * <p>口径逐字沿用 {@code InstHoldUpMapper#deleteByInstId}
     * （DELETE FROM fe_wf_inst_hold_up WHERE inst_id = ?），本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);
}
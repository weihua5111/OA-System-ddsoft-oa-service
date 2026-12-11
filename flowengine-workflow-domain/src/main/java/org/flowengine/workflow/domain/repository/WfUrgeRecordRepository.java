package org.flowengine.workflow.domain.repository;

/**
 * 催办记录（fe_wf_urge_record）仓储接口（domain 端口）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增：
 * 把彻底删除服务对 infrastructure WfUrgeRecordMapper 的依赖收敛为领域语义。
 * 按绞杀者范式<b>只放当前真正被调用的方法</b>。
 *
 * <p><b>与 {@link InstUrgeRepository} 刻意分立</b>：后者对应 fe_wf_inst_urge 表
 * （InstUrgeMapper），与本端口的 fe_wf_urge_record（WfUrgeRecordMapper）
 * 是两张不同的表，删除 SQL 不可互换。
 */
public interface WfUrgeRecordRepository {

    /**
     * 按流程实例 ID 物理删除催办记录行（彻底删除专用）。
     *
     * <p>口径逐字沿用 {@code WfUrgeRecordMapper#deleteByInstId}
     * （DELETE FROM fe_wf_urge_record WHERE inst_id = ?），本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);
}
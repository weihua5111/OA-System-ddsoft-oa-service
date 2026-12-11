package org.flowengine.workflow.domain.repository;

/**
 * 流程意见（ProcOpinion 列集）仓储接口（domain 端口）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增：
 * 把彻底删除服务对 infrastructure ProcOpinionMapper 的依赖收敛为领域语义。
 * 按绞杀者范式<b>只放当前真正被调用的方法</b>。
 *
 * <p><b>与 {@link OpinionRepository} 刻意分立</b>：两者背后是 fe_wf_opinion 表的
 * 两套不同列集 Mapper（OpinionMapper / ProcOpinionMapper），列集不可互换，
 * 删除 SQL 也各自绑定在自己的 Mapper 上，不得合并到同一端口实现。
 */
public interface ProcOpinionRepository {

    /**
     * 按流程实例 ID 物理删除意见行（彻底删除专用）。
     *
     * <p>口径逐字沿用 {@code ProcOpinionMapper#deleteByInstId}
     * （DELETE FROM fe_wf_opinion WHERE inst_id = ?），本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);
}
package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstBack;

import java.util.List;

/**
 * 流程退回记录仓储接口（domain 端口）。
 *
 * <p>AD-002 第二批（ProcessRejectApplicationService 注入端口化）新增：
 * 把 ProcessRejectApplicationService 对 infrastructure InstBackMapper/InstBackPO
 * 的依赖收敛为领域语义。按绞杀者范式<b>只放当前真正被调用的方法</b>，
 * 取数口径逐字沿用 {@code InstBackMapper#selectByInstId}，端口不追加任何过滤 / 排序。
 */
public interface InstBackRepository {

    /**
     * 按流程实例 ID 查询退回记录（退回历史面板用）。
     *
     * <p>口径逐字沿用 {@code InstBackMapper#selectByInstId}，
     * 过滤条件与排序由 Mapper 侧既有实现承载，本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 退回记录列表；Mapper 返回 null 时原样返回 null（薄委托，不做兜底替换）
     */
    List<InstBack> findByInstId(String instId);

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化） ====================

    /**
     * 按流程实例 ID 物理删除退回记录行（彻底删除专用）。
     *
     * <p>口径逐字沿用 {@code InstBackMapper#deleteByInstId}
     * （DELETE FROM fe_wf_inst_back WHERE inst_id = ?），本端口不做加工。
     * 注：同 Mapper 的 selectByInstId 原无 SQL 绑定（存量隐患），现已补 @Select 注解修复。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);

    // ==================== AD-002 第十三批新增（ProcessOperationService 注入端口化） ====================

    /**
     * 插入一条退回记录（MyBatis-Plus BaseMapper insert 语义原样转发）。
     *
     * <p>第十三批：等价替换 ProcessOperationService.backProcess/backToPreviousStep 的
     * {@code instBackMapper.insert(InstBackPO)} 直连；字段集与 InstBackPO 差分=0，
     * 调用方只填 instId/fromStepId/fromUserId/toStepId/toUserId/backTime/opinion，
     * 其余列保持 null 由 Mapper 既有落库口径处理。
     *
     * @param back 退回记录领域模型
     * @return 受影响行数（Mapper 返回值原样透传）
     */
    int insert(InstBack back);
}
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
}
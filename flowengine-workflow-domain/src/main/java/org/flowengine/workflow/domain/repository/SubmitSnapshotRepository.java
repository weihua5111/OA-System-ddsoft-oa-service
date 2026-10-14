package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.SubmitSnapshot;

import java.util.List;

/**
 * 提交快照仓储接口（domain 端口，对应 fe_wf_submit_snapshot 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：把 SubmitSnapshotService 对 infrastructure
 * SubmitSnapshotMapper/SubmitSnapshotPO 的依赖收敛为领域语义，
 * 出参用领域模型 {@link SubmitSnapshot}。只放当前真正被调用的方法。
 *
 * <p>本表的读写走 Mapper 里手写的 {@code @Insert} / {@code @Select}（含
 * {@code CURRENT_TIMESTAMP} 与 {@code ORDER BY created_at DESC}），
 * 适配器原样转发，不改写为 BaseMapper 语义。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface SubmitSnapshotRepository {

    /**
     * 写入一条提交快照。
     * <p>等价转发 {@code SubmitSnapshotMapper.insertSnapshot} 的 {@code @Insert}：
     * {@code created_at} 由 SQL 侧 {@code CURRENT_TIMESTAMP} 生成，
     * {@code healthy} 直接按 Boolean 下发，端口不做加工。
     *
     * @param snapshot 待写入的快照（id 允许为 null）
     * @return 受影响行数
     */
    int insertSnapshot(SubmitSnapshot snapshot);

    /**
     * 按实例ID查询快照列表（按创建时间倒序）。
     * <p>等价转发 {@code SubmitSnapshotMapper.selectByInstId} 的 {@code @Select}。
     *
     * @param instId 流程实例ID
     * @return 快照列表，未命中时返回空列表
     */
    List<SubmitSnapshot> findByInstId(String instId);
}

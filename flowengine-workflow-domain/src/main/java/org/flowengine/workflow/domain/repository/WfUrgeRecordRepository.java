package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.WfUrgeRecord;
import org.flowengine.workflow.domain.model.urge.UrgeRecord;

import java.util.List;

/**
 * 催办记录（fe_wf_urge_record）仓储接口（domain 端口）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增：
 * 把彻底删除服务对 infrastructure WfUrgeRecordMapper 的依赖收敛为领域语义。
 * 按绞杀者范式<b>只放当前真正被调用的方法</b>。
 *
 * <p>AD-002 第七批（UrgeApplicationService 注入端口化）扩展：催办动作
 * （urgeAllUsers/urgeSingleUser，含 Redis 限流与记录落库，实现委托 UrgeInfraService）
 * 与记录查询（findByInstId/findRecentByInstId）收进本端口。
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

    // ==================== AD-002 第七批新增（UrgeApplicationService 注入端口化） ====================

    /**
     * 催办全部待办人（含全局/单人 Redis 限流与逐人记录落库）。
     *
     * <p>口径逐字沿用 {@code UrgeInfraService#urgeAllUsers}：全局限流命中时全员 SKIPPED，
     * 单人限流命中时该人 SKIPPED，其余逐人落催办记录并记限流键。
     * 参数顺序与语义逐字保留，本端口不做加工。
     *
     * @return 逐人催办结果列表
     */
    List<UrgeRecord> urgeAllUsers(String instId, String procId, String procKey,
                                  String stepId, String stepName, String taskId,
                                  String urgeUserId, String urgeUserName,
                                  List<String> targetUserIds, List<String> targetUserNames);

    /**
     * 单独催办一人（含单人 Redis 限流与记录落库）。
     *
     * <p>口径逐字沿用 {@code UrgeInfraService#urgeSingleUser}：限流命中返回 SKIPPED，
     * 否则落催办记录并记限流键。参数顺序与语义逐字保留（remark 可为 null）。
     *
     * @return 单人催办结果
     */
    UrgeRecord urgeSingleUser(String instId, String procId, String procKey,
                              String stepId, String stepName, String taskId,
                              String urgeUserId, String urgeUserName,
                              String targetUserId, String targetUserName,
                              String remark);

    /**
     * 按流程实例 ID 查询催办记录列表。
     *
     * <p>口径逐字沿用 {@code UrgeInfraService#getUrgeRecords}
     * （转发 {@code WfUrgeRecordMapper#selectByInstId} 自定义 SQL），
     * 逐行转领域模型，过滤/排序全部由 Mapper 既有 SQL 承载。
     *
     * @param instId 流程实例ID
     * @return 催办记录列表；实现返回 null 时原样返回 null（薄委托，不做兜底替换）
     */
    List<WfUrgeRecord> findByInstId(String instId);

    /**
     * 按流程实例 ID 查询最近催办记录（条数上限）。
     *
     * <p>口径逐字沿用 {@code UrgeInfraService#getRecentUrgeRecords}
     * （转发 {@code WfUrgeRecordMapper#selectRecentByInstId} 自定义 SQL），
     * limit 原样转交，本端口不追加条件、不改排序。
     *
     * @param instId 流程实例ID
     * @param limit  条数上限
     * @return 催办记录列表；实现返回 null 时原样返回 null（薄委托）
     */
    List<WfUrgeRecord> findRecentByInstId(String instId, int limit);
}
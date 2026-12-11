package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.ForwardRecord;

import java.util.List;

/**
 * 任务转发记录仓储接口（DDD 端口）。
 *
 * <p>封装 {@code fe_wf_forward_record} 表的转发记录查询，应用层通过此接口访问转发记录，
 * 不再直接依赖 {@code ForwardRecordMapper} / {@code ForwardRecordPO}。
 *
 * <p><b>绞杀者模式</b>：本端口只放 {@code TaskForwardService} 真实调用的 4 个查询方法
 * （getForwardRecords / getForwardRecordsByTaskId / getForwardRecordsAsOriginal / getPendingForwardTasks）。
 * {@code ForwardRecordMapper} 上另有 selectByToUserId / selectByForwardUserId /
 * selectByParentForwardId / countPendingByToUserId / insertForwardRecord /
 * updateForwardStatus / updateNewTaskId / isForwardTarget / hasOriginalPermission /
 * deleteByInstId / deleteByProcId 等方法，或当前无 application 调用方，
 * 或属于写侧与权限判定职责（由别的 lane / 别的关注点承接），刻意不搬进本端口。
 *
 * <p>SQL 过滤条件（{@code del_flag = 0}）与排序（{@code forward_time DESC}）一字不加不减，
 * 全部保留在 Mapper 中，避免同一条口径出现两份实现后各自漂移。
 *
 */
public interface ForwardRecordRepository {

    /**
     * 查询某流程实例下的全部转发记录（按转发时间倒序）。
     *
     * @param instId 流程实例ID
     * @return 转发记录列表
     */
    List<ForwardRecord> getForwardRecords(String instId);

    /**
     * 查询某任务下的全部转发记录（按转发时间倒序）。
     *
     * @param taskId 任务ID
     * @return 转发记录列表
     */
    List<ForwardRecord> getForwardRecordsByTaskId(String taskId);

    /**
     * 查询用户作为原办理人的转发记录（按转发时间倒序）。
     *
     * @param userId 原办理人用户ID
     * @return 转发记录列表
     */
    List<ForwardRecord> getForwardRecordsAsOriginal(String userId);

    /**
     * 查询用户作为转发目标、且尚未处理（forward_status = 0）的转发记录（按转发时间倒序）。
     *
     * @param userId 转发目标用户ID
     * @return 待处理转发记录列表
     */
    List<ForwardRecord> getPendingForwardTasks(String userId);

    // ====================  AD-002 第二批新增（TaskForwardService 注入端口化） ====================

    /**
     * 插入转发记录（BaseMapper.insert 语义：null 列省略，由数据库默认值兜底）。
     *
     * <p>口径逐字沿用 {@code ForwardRecordMapper#insert}（BaseMapper.insert），
     * <b>不是</b> {@code insertForwardRecord}（显式列集自定义 SQL）——两者列集不同，
     * 不可互换；迁移前调用点走的就是 BaseMapper.insert。
     *
     * @param record 转发记录
     * @return 影响行数
     */
    int insert(ForwardRecord record);

    /**
     * 判断用户是否是该任务的转发目标。
     *
     * <p>口径逐字沿用 {@code ForwardRecordMapper#isForwardTarget}。
     *
     * @param userId 用户ID
     * @param taskId 任务ID
     * @return 是转发目标返回 true
     */
    boolean isForwardTarget(String userId, String taskId);

    /**
     * 判断用户是否是该任务的原办理人（保留权限的转发）。
     *
     * <p>口径逐字沿用 {@code ForwardRecordMapper#hasOriginalPermission}。
     *
     * @param userId 用户ID
     * @param taskId 任务ID
     * @return 原办理人且保留权限返回 true
     */
    boolean hasOriginalPermission(String userId, String taskId);

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化） ====================

    /**
     * 按流程实例 ID 物理删除转办记录行（彻底删除专用）。
     *
     * <p>口径逐字沿用 {@code ForwardRecordMapper#deleteByInstId}，本端口不做加工。
     *
     * @param instId 流程实例ID
     * @return 删除行数（Mapper 返回值原样透传）
     */
    int deleteByInstId(String instId);
}
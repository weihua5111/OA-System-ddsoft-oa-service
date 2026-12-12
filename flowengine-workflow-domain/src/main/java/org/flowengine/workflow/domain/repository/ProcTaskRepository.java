package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.task.ProcTask;

import java.util.List;

/**
 * 流程任务清理仓储端口（fe_wf_task，DDD 端口）。
 *
 * <p>AD-002 第八批（ModelApplicationService 注入端口化）新增：只承载模型彻底删除
 * 级联清理用到的「按流程定义 key 物理删除任务行」这一个动作。
 *
 * <p><b>为什么独立建端口而不复用 {@link TaskRepository}</b>：TaskRepository 的适配器
 * 落 {@code TaskMapper}（TaskPO 列集），本端口落 {@code ProcTaskMapper}（ProcTaskPO 列集），
 * 两者虽同表但列集/映射不同源，按第五批「列集不同源刻意分立」的先例分开，
 * 避免调用方误以为同一数据源。
 *
 * <p>AD-002 第十批（ProcessTaskApplicationService 注入端口化）扩展：
 * 分页查询/待办查询/按任务ID查询/按主键更新四个方法。
 */
public interface ProcTaskRepository {

    /**
     * 按流程定义 key 物理删除任务行（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code procTaskMapper.deleteByProcKey} 直连。
     *
     * @param procKey 流程定义 key（=modelKey）
     * @return 受影响行数
     */
    int deleteByProcKey(String procKey);

    // ==================== AD-002 第十批新增（ProcessTaskApplicationService 注入端口化） ====================

    /**
     * 分页查询流程任务（Wrapper 下沉适配器）。
     * <p>口径逐字沿用迁移前 ProcessTaskApplicationService.queryPage 的拼装：
     * assignee/procDefKey/procInstId/businessKey 非空白才追加等值，status 非 null 才追加等值，
     * {@code del_flag=0} 恒定追加，{@code ORDER BY create_time DESC}；
     * 分页 {@code Page((pageNum-1)*pageSize/pageSize+1, pageSize)}（整除口径保持）。
     *
     * @param assignee   办理人（可空/空白，此时不追加该条件）
     * @param status     任务状态（可空，此时不追加该条件）
     * @param procDefKey 流程定义Key（可空/空白，此时不追加该条件）
     * @param procInstId 流程实例ID（可空/空白，此时不追加该条件）
     * @param businessKey 业务Key（可空/空白，此时不追加该条件）
     * @param pageNum    页码（从 1 起）
     * @param pageSize   每页数量
     * @return 当页记录列表（selectPage().getRecords() 语义）
     */
    List<ProcTask> findPage(String assignee, Integer status, String procDefKey, String procInstId,
                            String businessKey, int pageNum, int pageSize);

    /**
     * 按办理人查询待办任务（自定义 SQL 原样转发：status IN (0,1)、del_flag 过滤、create_time 倒序）。
     *
     * @param assignee 办理人用户ID
     * @return 待办任务列表
     */
    List<ProcTask> findTodoByAssignee(String assignee);

    /**
     * 按任务ID查询（自定义 SQL 原样转发，投影不含 process_instance_id/definition_key 两列）。
     *
     * @param taskId 任务ID
     * @return 任务记录；未命中返回 null（与迁移前 PO==null 判断逐字等价）
     */
    ProcTask findByTaskId(String taskId);

    /**
     * 按主键更新（MyBatis-Plus BaseMapper.updateById 语义，仅更新非 null 列）。
     * <p>全字段转 PO 后原样转交，签收/完成的整行读改写口径不变。
     *
     * @param task 待更新任务
     * @return 受影响行数
     */
    int updateById(ProcTask task);
}
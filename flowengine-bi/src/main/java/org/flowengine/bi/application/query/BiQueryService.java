package org.flowengine.bi.application.query;

import org.flowengine.bi.application.query.dto.ProjectStatQueryDTO;
import org.flowengine.bi.application.query.dto.TaskStatQueryDTO;
import org.flowengine.bi.application.query.dto.WorkflowStatQueryDTO;
import org.flowengine.bi.application.query.vo.ProjectStatQueryVO;
import org.flowengine.bi.application.query.vo.TaskStatQueryVO;
import org.flowengine.bi.application.query.vo.WorkflowStatQueryVO;

/**
 * BI 查询服务接口
 * <p>
 * 隔离 BI 层与业务表直接耦合的核心抽象层。
 * 所有跨业务表的统计聚合查询必须通过此接口提供，不得在应用层直接持有业务 Mapper。
 * <p>
 * 核心原则：
 * <ul>
 *   <li>所有 SQL 查询必须显式指定列名，禁止 SELECT *</li>
 *   <li>查询结果映射到 BI 专属 VO/DTO，不暴露业务 PO 实体</li>
 *   <li>动态查询条件通过 DTO 封装，不允许在实现类中硬编码业务表字段</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface BiQueryService {

    // ========== 任务统计查询 ==========

    /**
     * 任务统计聚合查询（跨项目、跨部门聚合）
     * <p>
     * 查询条件由 TaskStatQueryDTO 约束，返回包含计数、维度聚合、趋势、排名等完整统计视图。
     *
     * @param queryDTO 查询条件（可为 null，表示全量统计）
     * @return 任务统计聚合结果
     */
    TaskStatQueryVO queryTaskStats(TaskStatQueryDTO queryDTO);

    /**
     * 任务总数查询
     *
     * @return 任务总数
     */
    Long queryTaskTotalCount();

    /**
     * 待办任务数查询
     *
     * @return 待办任务数（状态1+2）
     */
    Long queryTodoTaskCount();

    /**
     * 进行中任务数查询
     *
     * @return 进行中任务数（状态3）
     */
    Long queryInProgressTaskCount();

    /**
     * 已完成任务数查询
     *
     * @return 已完成任务数（状态5）
     */
    Long queryCompletedTaskCount();

    /**
     * 超期任务数查询
     *
     * @return 超期任务数（截止时间早于当前时间且未完成）
     */
    Long queryOverdueTaskCount();

    // ========== 项目统计查询 ==========

    /**
     * 项目统计聚合查询（跨任务聚合）
     * <p>
     * 查询条件由 ProjectStatQueryDTO 约束，返回包含计数、维度聚合、趋势、排名等完整统计视图。
     *
     * @param queryDTO 查询条件（可为 null，表示全量统计）
     * @return 项目统计聚合结果
     */
    ProjectStatQueryVO queryProjectStats(ProjectStatQueryDTO queryDTO);

    /**
     * 项目总数查询
     *
     * @return 项目总数
     */
    Long queryProjectTotalCount();

    /**
     * 延期项目数查询
     *
     * @return 延期项目数（状态4）
     */
    Long queryDelayedProjectCount();

    /**
     * 已完成项目数查询
     *
     * @return 已完成项目数（状态5）
     */
    Long queryCompletedProjectCount();

    // ========== 工作流统计查询 ==========

    /**
     * 工作流统计聚合查询
     * <p>
     * 查询条件由 WorkflowStatQueryDTO 约束，返回包含计数、维度聚合、趋势、排名等完整统计视图。
     *
     * @param queryDTO 查询条件（可为 null，表示全量统计）
     * @return 工作流统计聚合结果
     */
    WorkflowStatQueryVO queryWorkflowStats(WorkflowStatQueryDTO queryDTO);

    /**
     * 工作流实例总数查询
     *
     * @return 流程实例总数
     */
    Long queryWorkflowTotalCount();

    /**
     * 运行中工作流数查询
     *
     * @return 运行中工作流数
     */
    Long queryRunningWorkflowCount();

    /**
     * 已完成工作流数查询
     *
     * @return 已完成工作流数
     */
    Long queryCompletedWorkflowCount();

    /**
     * 已取消工作流数查询
     *
     * @return 已取消工作流数
     */
    Long queryCancelledWorkflowCount();
}

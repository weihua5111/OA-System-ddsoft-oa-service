package org.flowengine.oaproject.task.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.oaproject.task.application.dto.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public interface OaTaskService {

    IPage<OaTaskVO> queryTaskPage(OaTaskQueryDTO query);

    OaTaskVO getTaskDetail(Long id);

    /**  查看详情并写查看日志（仅控制器入口调用，内部调用走单参方法） */
    OaTaskVO getTaskDetail(Long id, Long operatorId, String operatorName);

    OaTaskVO getTaskByTaskNo(String taskNo);

    /**
     * 查询指定任务的直接子任务列表（parent_id = taskId，只下钻一层）。
     *
     * <p>：任务分解面板与「检查事项必须关联子任务」的下拉都依赖此查询，
     * 现有 /page 接口的 OaTaskQueryDTO 无 parentId 条件，树接口返回的是 TaskTreeVO 结构，均不适用。
     */
    List<OaTaskVO> getChildren(Long taskId);

    Long createTask(OaTaskCreateDTO dto, Long userId, String userName);

    /** 当前负责人（供 Action Mesh 判断更新任务时是否发生分派）。 */
    Long getTaskOwnerId(Long id);

    void updateTask(OaTaskUpdateDTO dto, Long userId, String userName);

    void deleteTask(Long id, Long userId, String userName);

    void batchDeleteTasks(List<Long> ids, Long userId, String userName);

    void updateTaskStatus(Long id, Integer status, Long userId, String userName);

    /**
     * 带原因的状态流转。前端抽屉与监控台改状态时都会让用户填写原因，
     * 此前控制器不接收该参数，原因被静默丢弃，日志只剩「进行中 → 已完成」看不出改动依据。
     * 保留 4 参版本供内部事务方法（finish/pause/acceptance 等）委托，避免为一句原因
     * 改动 7 处内部调用点。
     */
    void updateTaskStatus(Long id, Integer status, String reason, Long userId, String userName);

    void updateTaskProgress(Long id, Integer progress, Long userId, String userName);

    void finishTask(Long id, Long userId, String userName);

    void unfinishTask(Long id, Long userId, String userName);

    /**
     * 暂停任务（进行中 → 已暂停，暂停不计逾期）
     */
    void pauseTask(Long id, Long userId, String userName);

    /**
     * 恢复任务（已暂停 → 进行中）
     */
    void resumeTask(Long id, Long userId, String userName);

    /**
     * 提交任务（进行中 → 待提交，执行人提交完成申请）
     */
    void submitTask(Long id, Long userId, String userName);

    /**
     * 提交验收（待提交 → 待验收）
     */
    void submitForAccept(Long id, Long userId, String userName);

    /**
     * 验收驳回（待提交/待验收 → 进行中），需填原因
     */
    void rejectTask(Long id, String reason, Long userId, String userName);

    void batchUpdateStatus(List<Long> ids, Integer status, Long userId, String userName);

    void assignExecutor(Long id, Long executorId, String executorName, Long userId, String userName);

    List<OaTaskVO> getTaskListView(OaTaskQueryDTO query);

    List<KanbanColumnVO> getKanbanView(OaTaskQueryDTO query);

    List<GanttTaskVO> getGanttView(OaTaskQueryDTO query);

    List<TaskTreeVO> getTreeView(OaTaskQueryDTO query);

    OaTaskStatisticsVO getTaskStatistics(Long userId, Long projectId);

    OaTaskStatisticsVO getMyTaskStatistics(Long userId);

    void markAsRead(Long id, Long userId);

    /** 按人阅读回执清单（P1-06） */
    List<Object> getReadReceipts(Long taskId);

    Long copyTask(Long id, Long userId, String userName);

    /** 复制任务（P1-13：withChildren 带整棵子树/检查项/成员） */
    Long copyTask(Long id, boolean withChildren, Long userId, String userName);

    void moveToProject(Long id, Long projectId, String projectName, Long userId, String userName);

    void convertToChildTask(Long id, Long parentId, Long userId, String userName);

    void upgradeToParentTask(Long id, Long userId, String userName);

    void addTeamWorker(Long id, String userIds, Long userId, String userName);

    void deleteTeamWorker(Long id, Long workerId, String userName);

    List<Object> getTeamWorkerList(Long taskId);

    void addPredecessor(Long id, Long predecessorId, String userName);

    /** 添加前驱依赖（P1-05：FS/SS/FF/SF + 滞后天数 + 环检测） */
    void addPredecessor(Long id, Long predecessorId, String depType, Integer lagDays, String userName);

    void deletePredecessor(Long id, Long predecessorId);

    List<Object> getPredecessorList(Long taskId);

    void addSuccessor(Long id, Long successorId, String userName);

    void deleteSuccessor(Long id, Long successorId);

    List<Object> getSuccessorList(Long taskId);

    List<OaTaskVO> getFavoriteTasks(Long userId);

    void addFavorite(Long id, Long userId);

    void removeFavorite(Long id, Long userId);

    boolean isFavorite(Long id, Long userId);

    /**
     * AI 能力 task.update 的领域写入口：租户守卫 + 负责人/创建人校验 + 参数校验 + 事务。
     * status 为领域 9 态编码（1～9），经状态机流转；title/description 空串视为不改。
     */
    Map<String, Object> updateTaskFromCapability(String tenantId, Long userId, String userName, Long id,
                                                 String title, String description, Integer status,
                                                 Integer priority, Integer progress, LocalDateTime dueDate);

    /**
     * AI 能力 task.delete 的领域写入口：租户守卫 + 事务。
     * 按领域语义执行（协作者可删、级联子树软删与日志，ADR-002 行为变更已备案）。
     */
    Map<String, Object> deleteTaskFromCapability(String tenantId, Long userId, String userName, Long id);

    /**
     * AI 能力 task.member.add 的领域写入口：租户守卫 + 负责人/创建人校验 + 用户校验 + 幂等。
     */
    Map<String, Object> addTaskMemberFromCapability(String tenantId, Long userId, String userName,
                                                    Long taskId, Long memberUserId);
}

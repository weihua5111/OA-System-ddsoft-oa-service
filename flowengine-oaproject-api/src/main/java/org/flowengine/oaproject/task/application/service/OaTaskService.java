package org.flowengine.oaproject.task.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.oaproject.task.application.dto.*;

import java.util.List;

public interface OaTaskService {

    IPage<OaTaskVO> queryTaskPage(OaTaskQueryDTO query);

    OaTaskVO getTaskDetail(Long id);

    OaTaskVO getTaskByTaskNo(String taskNo);

    Long createTask(OaTaskCreateDTO dto, Long userId, String userName);

    void updateTask(OaTaskUpdateDTO dto, Long userId, String userName);

    void deleteTask(Long id, Long userId, String userName);

    void batchDeleteTasks(List<Long> ids, Long userId, String userName);

    void updateTaskStatus(Long id, Integer status, Long userId, String userName);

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

    Long copyTask(Long id, Long userId, String userName);

    void moveToProject(Long id, Long projectId, String projectName, Long userId, String userName);

    void convertToChildTask(Long id, Long parentId, Long userId, String userName);

    void upgradeToParentTask(Long id, Long userId, String userName);

    void addTeamWorker(Long id, String userIds, Long userId, String userName);

    void deleteTeamWorker(Long id, Long workerId, String userName);

    List<Object> getTeamWorkerList(Long taskId);

    void addPredecessor(Long id, Long predecessorId, String userName);

    void deletePredecessor(Long id, Long predecessorId);

    List<Object> getPredecessorList(Long taskId);

    void addSuccessor(Long id, Long successorId, String userName);

    void deleteSuccessor(Long id, Long successorId);

    List<Object> getSuccessorList(Long taskId);

    List<OaTaskVO> getFavoriteTasks(Long userId);

    void addFavorite(Long id, Long userId);

    void removeFavorite(Long id, Long userId);

    boolean isFavorite(Long id, Long userId);
}

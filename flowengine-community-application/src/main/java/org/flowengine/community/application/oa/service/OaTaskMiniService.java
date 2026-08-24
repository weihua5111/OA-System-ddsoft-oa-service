package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * OA任务Mini服务接口
 * <p>
 * 提供任务管理的高级功能：收藏、订阅、指派、催办、前后置任务、周视图、日历视图等。
 * 架构约束：Application 层禁止直接引用 Infrastructure PO/Mapper 类型。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskMiniService {

    // ========== 任务列表查询 ==========

    /**
     * 分页查询待办任务列表
     */
    IPage<Map<String, Object>> findTaskMiniPage(String keyword, Integer status, Integer priority,
                                      String relatedType, String type, String label,
                                      String projectId, LocalDateTime beginCreateDate,
                                      LocalDateTime endCreateDate, LocalDateTime beginDeadline,
                                      LocalDateTime endDeadline, String userId,
                                      int pageNo, int pageSize);

    /**
     * 查询待办任务列表(不分页)
     */
    List<Map<String, Object>> findTaskMiniList(String keyword, Integer status, Integer priority,
                                    String relatedType, String type, String label,
                                    String projectId, LocalDateTime beginCreateDate,
                                    LocalDateTime endCreateDate, LocalDateTime beginDeadline,
                                    LocalDateTime endDeadline, String userId);

    // ========== 周视图 & 日历视图 ==========

    /**
     * 周工作视图任务列表
     */
    List<Map<String, Object>> findWeeklyView(String relatedType, Integer status,
                                  LocalDateTime beginDate, LocalDateTime endDate, String userId);

    /**
     * 日历视图任务列表
     */
    List<Map<String, Object>> findCalendarView(String relatedType,
                                   LocalDateTime beginDate, LocalDateTime endDate, String userId);

    /**
     * 日历任务数量统计
     */
    int findCalendarCount(LocalDateTime beginDate, LocalDateTime endDate, String userId);

    // ========== 角标统计 ==========

    /**
     * 任务角标统计(多状态)
     */
    Map<String, Object> findMiniCountStat(String relatedType, String userId);

    // ========== 收藏 & 订阅 ==========

    /**
     * 收藏任务
     */
    void addFavorite(String taskId, String userId);

    /**
     * 取消收藏任务
     */
    void cancelFavorite(String taskId, String userId);

    /**
     * 查询收藏任务列表
     */
    List<Map<String, Object>> findFavorites(String userId, String keyword);

    /**
     * 订阅任务
     */
    void subscribe(String taskId, String userId);

    /**
     * 取消订阅任务
     */
    void unsubscribe(String taskId, String userId);

    // ========== 任务状态操作 ==========

    /**
     * 开始任务
     */
    void startTask(String taskId, String userId);

    /**
     * 暂停任务
     */
    void pauseTask(String taskId, String userId);

    /**
     * 启动/恢复任务
     */
    void resumeTask(String taskId, String userId);

    /**
     * 完成任务
     */
    void finishTask(String taskId, String userId);

    /**
     * 取消完成任务
     */
    void cancelFinish(String taskId, String userId);

    // ========== 指派 & 协作 ==========

    /**
     * 指派任务
     */
    void assignTask(String taskId, String userIds, String type, String memo, String userId);

    /**
     * 删除任务参与人
     */
    void removeTaskMember(String taskId, String memberUserId);

    // ========== 前后置任务 & 子任务 ==========

    /**
     * 设置前置任务
     */
    void setPredecessor(String taskId, String predecessorId, String userId);

    /**
     * 设置后置任务
     */
    void setSuccessor(String taskId, String successorId, String userId);

    /**
     * 删除前后置任务
     */
    void removeRelation(String taskId, String relatedId, String relatedType);

    /**
     * 设置子任务
     */
    void setChildTask(String taskId, String parentId, String userId);

    /**
     * 取消子任务关联
     */
    void removeParentTask(String taskId, String userId);

    // ========== 任务树 ==========

    /**
     * 获取任务树
     */
    List<Map<String, Object>> findTaskTree();

    // ========== 任务日志 ==========

    /**
     * 获取任务日志列表
     */
    List<Map<String, Object>> findTaskLogList(String taskId, String userId, int pageNo, int pageSize);

    // ========== 任务催办 ==========

    /**
     * 任务催办
     */
    void urgeTask(String taskId, String orderId, String userIds, String content, String title, String operatorId);

    /**
     * 根据ID查询任务
     */
    Map<String, Object> getById(String id);

    // ========== Mapper 委托接口（Application 层不直接依赖 Infrastructure） ==========

    /**
     * Mapper 委托接口
     */
    interface OaTaskMiniMapperDelegate {
        IPage<Map<String, Object>> selectTaskMiniPage(
                com.baomidou.mybatisplus.extension.plugins.pagination.Page<?> page,
                String keyword, Integer status, Integer priority,
                String relatedType, String type, String label,
                String projectId, LocalDateTime beginCreateDate, LocalDateTime endCreateDate,
                LocalDateTime beginDeadline, LocalDateTime endDeadline, String userId);
        List<Map<String, Object>> selectTaskMiniList(
                String keyword, Integer status, Integer priority,
                String relatedType, String type, String label,
                String projectId, LocalDateTime beginCreateDate, LocalDateTime endCreateDate,
                LocalDateTime beginDeadline, LocalDateTime endDeadline, String userId);
        List<Map<String, Object>> selectWeeklyView(String relatedType, Integer status,
                LocalDateTime beginDate, LocalDateTime endDate, String userId);
        List<Map<String, Object>> selectCalendarView(String relatedType,
                LocalDateTime beginDate, LocalDateTime endDate, String userId);
        int selectCalendarCount(LocalDateTime beginDate, LocalDateTime endDate, String userId);
        Map<String, Object> selectTaskMiniCountByStatus(String userId, String relatedType);
        void insertFavorite(String taskId, String userId);
        void deleteFavorite(String taskId, String userId);
        void updateFavoriteStatus(String taskId, int status);
        int countFavoriteByTaskAndUser(String taskId, String userId);
        int countFavoriteByTask(String taskId);
        void insertSubscribe(String taskId, String userId);
        void deleteSubscribe(String taskId, String userId);
        void updateSubscribeStatus(String taskId, int status);
        int countSubscribeByTaskAndUser(String taskId, String userId);
        int countSubscribeByTask(String taskId);
        void updateTaskByMap(Map<String, Object> data);
        void batchInsertTaskMember(String taskId, String userIds, String type, String userId);
        void deleteTaskMember(String taskId, String memberUserId);
        void updateTaskPredecessor(String taskId, String predecessorId);
        void updateTaskSuccessor(String taskId, String successorId);
        void insertTaskRelation(String taskId, String relatedId, String relatedType);
        void deleteTaskRelation(String taskId, String relatedId, String relatedType);
        void updateTaskParent(String taskId, String parentId);
        List<Map<String, Object>> selectTaskTree();
        List<Map<String, Object>> selectTaskMiniLogList(String taskId, String userId, int pageNo, int pageSize);
        Object selectById(String id);
        List<Map<String, Object>> selectFavoriteTasks(String userId, String keyword);
    }
}

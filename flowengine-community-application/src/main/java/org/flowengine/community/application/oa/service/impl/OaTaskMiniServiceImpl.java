package org.flowengine.community.application.oa.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.service.OaTaskMiniService;
import org.flowengine.community.common.oa.OaConstants;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * OA任务Mini应用服务实现
 * <p>
 * 架构约束：仅通过 OaTaskMiniService.OaTaskMiniMapperDelegate 接口访问数据库，
 * 不直接依赖 Infrastructure PO/Mapper 类型。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class OaTaskMiniServiceImpl implements OaTaskMiniService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OaTaskMiniServiceImpl.class);

    @Qualifier("oaTaskMiniServiceImplDelegate")
    private final OaTaskMiniService.OaTaskMiniMapperDelegate taskMiniMapper;
    private final OaCacheService cacheService;

    /**
     * 分页查询待办任务列表
     */
    public IPage<Map<String, Object>> findTaskMiniPage(String keyword, Integer status, Integer priority,
                                              String relatedType, String type, String label,
                                              String projectId, LocalDateTime beginCreateDate,
                                              LocalDateTime endCreateDate, LocalDateTime beginDeadline,
                                              LocalDateTime endDeadline, String userId,
                                              int pageNo, int pageSize) {
        long start = System.currentTimeMillis();

        String cacheKey = String.format("mini:page:%s:%s:%s:%s:%s:%s:%s:%s:%s:%s:%s:%s:%d:%d",
                keyword, status, priority, relatedType, type, label, projectId,
                beginCreateDate, endCreateDate, beginDeadline, endDeadline, userId, pageNo, pageSize);

        @SuppressWarnings("unchecked")
        var cached = (IPage<Map<String, Object>>) cacheService.getFromL1TaskList(cacheKey);
        if (cached != null) {
            return cached;
        }

        IPage<Map<String, Object>> page = taskMiniMapper.selectTaskMiniPage(
                new Page<>(pageNo, pageSize), keyword, status, priority, relatedType,
                type, label, projectId, beginCreateDate, endCreateDate,
                beginDeadline, endDeadline, userId);

        cacheService.setToL1TaskList(cacheKey, page, 60);
        log.info("[Performance] TaskMini page query, cost={}ms, total={}", System.currentTimeMillis() - start, page.getTotal());

        return page;
    }

    /**
     * 查询待办任务列表(不分页)
     */
    public List<Map<String, Object>> findTaskMiniList(String keyword, Integer status, Integer priority,
                                            String relatedType, String type, String label,
                                            String projectId, LocalDateTime beginCreateDate,
                                            LocalDateTime endCreateDate, LocalDateTime beginDeadline,
                                            LocalDateTime endDeadline, String userId) {
        long start = System.currentTimeMillis();
        List<Map<String, Object>> list = taskMiniMapper.selectTaskMiniList(
                keyword, status, priority, relatedType, type, label, projectId,
                beginCreateDate, endCreateDate, beginDeadline, endDeadline, userId);
        log.info("[Performance] TaskMini list query, cost={}ms, size={}", System.currentTimeMillis() - start, list.size());
        return list;
    }

    /**
     * 周工作视图任务列表
     */
    public List<Map<String, Object>> findWeeklyView(String relatedType, Integer status,
                                          LocalDateTime beginDate, LocalDateTime endDate, String userId) {
        long start = System.currentTimeMillis();
        List<Map<String, Object>> list = taskMiniMapper.selectWeeklyView(relatedType, status, beginDate, endDate, userId);
        log.info("[Performance] Weekly view query, cost={}ms, size={}", System.currentTimeMillis() - start, list.size());
        return list;
    }

    /**
     * 日历视图任务列表
     */
    public List<Map<String, Object>> findCalendarView(String relatedType,
                                           LocalDateTime beginDate, LocalDateTime endDate, String userId) {
        long start = System.currentTimeMillis();
        List<Map<String, Object>> list = taskMiniMapper.selectCalendarView(relatedType, beginDate, endDate, userId);
        log.info("[Performance] Calendar view query, cost={}ms, size={}", System.currentTimeMillis() - start, list.size());
        return list;
    }

    /**
     * 日历任务数量统计
     */
    public int findCalendarCount(LocalDateTime beginDate, LocalDateTime endDate, String userId) {
        return taskMiniMapper.selectCalendarCount(beginDate, endDate, userId);
    }

    /**
     * 任务角标统计(多状态)
     */
    public Map<String, Object> findMiniCountStat(String relatedType, String userId) {
        String cacheKey = String.format("mini:stat:%s:%s", relatedType, userId);

        @SuppressWarnings("unchecked")
        var cached = (Map<String, Object>) cacheService.getFromL1TaskStat(cacheKey);
        if (cached != null) {
            return cached;
        }

        Map<String, Object> stat = taskMiniMapper.selectTaskMiniCountByStatus(userId, relatedType);
        cacheService.setToL1TaskStat(cacheKey, stat, 30);
        return stat;
    }

    /**
     * 收藏任务
     */
    @Transactional
    public void addFavorite(String taskId, String userId) {
        long start = System.currentTimeMillis();
        if (isFavorited(taskId, userId)) return;
        taskMiniMapper.insertFavorite(taskId, userId);
        taskMiniMapper.updateFavoriteStatus(taskId, 1);
        cacheService.evictTaskDetailCache(taskId);
        cacheService.evictTaskListCache();
        log.info("[Performance] Task favorite added, taskId={}, cost={}ms", taskId, System.currentTimeMillis() - start);
    }

    /**
     * 取消收藏任务
     */
    @Transactional
    public void cancelFavorite(String taskId, String userId) {
        long start = System.currentTimeMillis();
        taskMiniMapper.deleteFavorite(taskId, userId);
        if (!hasFavorite(taskId)) {
            taskMiniMapper.updateFavoriteStatus(taskId, 0);
        }
        cacheService.evictTaskDetailCache(taskId);
        cacheService.evictTaskListCache();
        log.info("[Performance] Task favorite removed, taskId={}, cost={}ms", taskId, System.currentTimeMillis() - start);
    }

    /**
     * 查询收藏任务列表
     */
    public List<Map<String, Object>> findFavorites(String userId, String keyword) {
        long start = System.currentTimeMillis();
        List<Map<String, Object>> list = taskMiniMapper.selectFavoriteTasks(userId, keyword);
        log.info("[Performance] Favorites query, cost={}ms, size={}", System.currentTimeMillis() - start, list.size());
        return list;
    }

    /**
     * 订阅任务
     */
    @Transactional
    public void subscribe(String taskId, String userId) {
        if (isSubscribed(taskId, userId)) return;
        taskMiniMapper.insertSubscribe(taskId, userId);
        taskMiniMapper.updateSubscribeStatus(taskId, 1);
        cacheService.evictTaskDetailCache(taskId);
    }

    /**
     * 取消订阅任务
     */
    @Transactional
    public void unsubscribe(String taskId, String userId) {
        taskMiniMapper.deleteSubscribe(taskId, userId);
        if (!hasSubscriber(taskId)) {
            taskMiniMapper.updateSubscribeStatus(taskId, 0);
        }
        cacheService.evictTaskDetailCache(taskId);
    }

    /**
     * 开始任务
     */
    @Transactional
    public void startTask(String taskId, String userId) {
        long start = System.currentTimeMillis();
        Map<String, Object> task = new HashMap<>();
        task.put("id", Long.parseLong(taskId));
        task.put("status", String.valueOf(OaConstants.TASK_STATUS_ONGOING));
        task.put("updateBy", userId);
        task.put("updateTime", LocalDateTime.now());
        taskMiniMapper.updateTaskByMap(task);
        cacheService.evictTaskDetailCache(taskId);
        cacheService.evictTaskListCache();
        log.info("[Performance] Task started, taskId={}, cost={}ms", taskId, System.currentTimeMillis() - start);
    }

    /**
     * 暂停任务
     */
    @Transactional
    public void pauseTask(String taskId, String userId) {
        long start = System.currentTimeMillis();
        Map<String, Object> task = new HashMap<>();
        task.put("id", Long.parseLong(taskId));
        task.put("status", String.valueOf(OaConstants.TASK_STATUS_PAUSE));
        task.put("updateBy", userId);
        task.put("updateTime", LocalDateTime.now());
        taskMiniMapper.updateTaskByMap(task);
        cacheService.evictTaskDetailCache(taskId);
        cacheService.evictTaskListCache();
        log.info("[Performance] Task paused, taskId={}, cost={}ms", taskId, System.currentTimeMillis() - start);
    }

    /**
     * 启动/恢复任务
     */
    @Transactional
    public void resumeTask(String taskId, String userId) {
        long start = System.currentTimeMillis();
        Map<String, Object> task = new HashMap<>();
        task.put("id", Long.parseLong(taskId));
        task.put("status", String.valueOf(OaConstants.TASK_STATUS_ONGOING));
        task.put("updateBy", userId);
        task.put("updateTime", LocalDateTime.now());
        taskMiniMapper.updateTaskByMap(task);
        cacheService.evictTaskDetailCache(taskId);
        cacheService.evictTaskListCache();
        log.info("[Performance] Task resumed, taskId={}, cost={}ms", taskId, System.currentTimeMillis() - start);
    }

    /**
     * 完成任务
     */
    @Transactional
    public void finishTask(String taskId, String userId) {
        long start = System.currentTimeMillis();
        Map<String, Object> task = new HashMap<>();
        task.put("id", Long.parseLong(taskId));
        task.put("status", String.valueOf(OaConstants.TASK_STATUS_FINISHED));
        task.put("finishDate", LocalDateTime.now());
        task.put("finishUser", userId);
        task.put("updateBy", userId);
        task.put("updateTime", LocalDateTime.now());
        taskMiniMapper.updateTaskByMap(task);
        cacheService.evictTaskDetailCache(taskId);
        cacheService.evictTaskListCache();
        log.info("[Performance] Task finished, taskId={}, cost={}ms", taskId, System.currentTimeMillis() - start);
    }

    /**
     * 取消完成任务
     */
    @Transactional
    public void cancelFinish(String taskId, String userId) {
        long start = System.currentTimeMillis();
        Map<String, Object> task = new HashMap<>();
        task.put("id", Long.parseLong(taskId));
        task.put("status", String.valueOf(OaConstants.TASK_STATUS_ONGOING));
        task.put("finishDate", null);
        task.put("finishUser", null);
        task.put("updateBy", userId);
        task.put("updateTime", LocalDateTime.now());
        taskMiniMapper.updateTaskByMap(task);
        cacheService.evictTaskDetailCache(taskId);
        cacheService.evictTaskListCache();
        log.info("[Performance] Task finish cancelled, taskId={}, cost={}ms", taskId, System.currentTimeMillis() - start);
    }

    /**
     * 指派任务
     */
    @Transactional
    public void assignTask(String taskId, String userIds, String type, String memo, String userId) {
        long start = System.currentTimeMillis();
        taskMiniMapper.batchInsertTaskMember(taskId, userIds, type, userId);
        cacheService.evictTaskDetailCache(taskId);
        cacheService.evictTaskListCache();
        log.info("[Performance] Task assigned, taskId={}, userIds={}, cost={}ms", taskId, userIds, System.currentTimeMillis() - start);
    }

    /**
     * 删除任务参与人
     */
    @Transactional
    public void removeTaskMember(String taskId, String memberUserId) {
        taskMiniMapper.deleteTaskMember(taskId, memberUserId);
        cacheService.evictTaskDetailCache(taskId);
    }

    /**
     * 设置前置任务
     */
    @Transactional
    public void setPredecessor(String taskId, String predecessorId, String userId) {
        taskMiniMapper.updateTaskPredecessor(taskId, predecessorId);
        taskMiniMapper.insertTaskRelation(taskId, predecessorId, "1");
        cacheService.evictTaskDetailCache(taskId);
    }

    /**
     * 设置后置任务
     */
    @Transactional
    public void setSuccessor(String taskId, String successorId, String userId) {
        taskMiniMapper.updateTaskSuccessor(taskId, successorId);
        taskMiniMapper.insertTaskRelation(taskId, successorId, "2");
        cacheService.evictTaskDetailCache(taskId);
    }

    /**
     * 删除前后置任务
     */
    @Transactional
    public void removeRelation(String taskId, String relatedId, String relatedType) {
        taskMiniMapper.deleteTaskRelation(taskId, relatedId, relatedType);
        cacheService.evictTaskDetailCache(taskId);
    }

    /**
     * 设置子任务
     */
    @Transactional
    public void setChildTask(String taskId, String parentId, String userId) {
        taskMiniMapper.updateTaskParent(taskId, parentId);
        cacheService.evictTaskDetailCache(taskId);
        cacheService.evictTaskDetailCache(parentId);
    }

    /**
     * 取消子任务关联
     */
    @Transactional
    public void removeParentTask(String taskId, String userId) {
        taskMiniMapper.updateTaskParent(taskId, null);
        cacheService.evictTaskDetailCache(taskId);
    }

    /**
     * 获取任务树
     */
    public List<Map<String, Object>> findTaskTree() {
        long start = System.currentTimeMillis();
        List<Map<String, Object>> tree = taskMiniMapper.selectTaskTree();
        log.info("[Performance] Task tree query, cost={}ms, size={}", System.currentTimeMillis() - start, tree.size());
        return tree;
    }

    /**
     * 获取任务日志列表
     */
    public List<Map<String, Object>> findTaskLogList(String taskId, String userId, int pageNo, int pageSize) {
        long start = System.currentTimeMillis();
        List<Map<String, Object>> logs = taskMiniMapper.selectTaskMiniLogList(taskId, userId, pageNo, pageSize);
        log.info("[Performance] Task log list, taskId={}, cost={}ms", taskId, System.currentTimeMillis() - start);
        return logs;
    }

    /**
     * 任务催办
     */
    public void urgeTask(String taskId, String orderId, String userIds, String content, String title, String operatorId) {
        long start = System.currentTimeMillis();
        log.info("[UrgeTask] TaskId={}, orderId={}, userIds={}, content={}, operatorId={}",
                taskId, orderId, userIds, content, operatorId);
        log.info("[Performance] UrgeTask completed, cost={}ms", System.currentTimeMillis() - start);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getById(String id) {
        return (Map<String, Object>) taskMiniMapper.selectById(id);
    }

    // ========== 内部辅助方法 ==========

    protected boolean isFavorited(String taskId, String userId) {
        return taskMiniMapper.countFavoriteByTaskAndUser(taskId, userId) > 0;
    }

    protected boolean hasFavorite(String taskId) {
        return taskMiniMapper.countFavoriteByTask(taskId) > 0;
    }

    protected boolean isSubscribed(String taskId, String userId) {
        return taskMiniMapper.countSubscribeByTaskAndUser(taskId, userId) > 0;
    }

    protected boolean hasSubscriber(String taskId) {
        return taskMiniMapper.countSubscribeByTask(taskId) > 0;
    }
}

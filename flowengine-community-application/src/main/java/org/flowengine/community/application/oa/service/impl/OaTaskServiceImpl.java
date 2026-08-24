package org.flowengine.community.application.oa.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.service.OaTaskService;
import org.flowengine.community.common.oa.OaConstants;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * OA任务应用服务实现
 * <p>
 * 显式 bean 名 "communityOaTaskServiceImpl" 是为了和
 * org.flowengine.oaproject.task.application.service.impl.OaTaskServiceImpl
 * 区分开——两个 Impl 类同名，Spring 默认按类名生成 bean 名时会冲突。
 * <p>
 * 架构约束：
 * - 不直接依赖 Infrastructure PO/Mapper
 * - 通过 OaTaskService.OaTaskMapperDelegate 接口访问数据库
 * - 内部构造 Infrastructure PO（仅在实现层可见），对外仅暴露 Map/Object
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service("communityOaTaskServiceImpl")
@RequiredArgsConstructor
public class OaTaskServiceImpl implements OaTaskService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OaTaskServiceImpl.class);

    @Qualifier("oaTaskServiceImplDelegate")
    private final OaTaskService.OaTaskMapperDelegate taskMapper;
    private final OaCacheService cacheService;

    /**
     * 分页查询任务列表(多级缓存)
     */
    public IPage<Map<String, Object>> findTaskPage(String keyword, Integer status, Integer priority,
                                         String joinType, List<String> searchUsers,
                                         String nodeId, String projectId, String userId,
                                         int pageNo, int pageSize) {
        String cacheKey = String.format("%s:%s:%s:%s:%s:%s:%s:%d:%d",
                keyword, status, priority, joinType, nodeId, projectId, userId, pageNo, pageSize);

        @SuppressWarnings("unchecked")
        var cached = (IPage<Map<String, Object>>) cacheService.getTaskListFromL1(cacheKey);
        if (cached != null) {
            return cached;
        }

        var cachedL2 = cacheService.getFromL2TaskList(cacheKey);
        if (cachedL2 != null) {
            cacheService.setTaskListToL1(cacheKey, cachedL2);
            @SuppressWarnings("unchecked")
            var result = (IPage<Map<String, Object>>) cachedL2;
            return result;
        }

        long start = System.currentTimeMillis();
        IPage<Map<String, Object>> page = taskMapper.selectTaskPage(new Page<>(pageNo, pageSize),
                keyword, status, priority, joinType, searchUsers, nodeId, projectId, userId);
        long cost = System.currentTimeMillis() - start;
        log.info("Task list query, cost={}ms, total={}", cost, page.getTotal());

        cacheService.setTaskListToL1(cacheKey, page);
        cacheService.setToL2TaskList(cacheKey, page);

        return page;
    }

    /**
     * 查询任务详情(多级缓存)
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> findTaskDetail(String id) {
        var cached = cacheService.getTaskDetailFromL1(id);
        if (cached != null) {
            return (Map<String, Object>) cached;
        }

        var cachedL2 = cacheService.getFromL2TaskDetail(id);
        if (cachedL2 != null) {
            cacheService.setTaskDetailToL1(id, cachedL2);
            return (Map<String, Object>) cachedL2;
        }

        long start = System.currentTimeMillis();
        Map<String, Object> task = taskMapper.selectTaskDetailById(id);
        if (task != null) {
            cacheService.setTaskDetailToL1(id, task);
            cacheService.setToL2TaskDetail(id, task);
        }
        log.info("Task detail query id={}, cost={}ms", id, System.currentTimeMillis() - start);

        return task;
    }

    /**
     * 统计任务数量
     */
    public Map<String, Object> countTaskStat(String userId, String searchType, Integer priority,
                                              String joinType, String title, List<String> searchUsers) {
        String cacheKey = String.format("%s:%s:%s:%s:%s:%s", userId, searchType, priority, joinType, title, searchUsers);

        @SuppressWarnings("unchecked")
        var cached = (Map<String, Object>) cacheService.getFromL1TaskStat(cacheKey);
        if (cached != null) {
            return cached;
        }

        Map<String, Object> stat = taskMapper.selectTaskCountStat(userId, searchType, priority, joinType, title, searchUsers);
        cacheService.setToL1TaskStat(cacheKey, stat, 30);

        return stat;
    }

    /**
     * 创建任务(分布式锁 + 缓存刷新)
     */
    @Transactional
    public String createTask(Map<String, Object> taskData, String userId) {
        long start = System.currentTimeMillis();

        String lockKey = OaConstants.LOCK_TASK_CREATE + userId;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            String taskNo = taskMapper.selectTaskSerialNo();
            taskData.put("taskNo", taskNo);
            taskData.put("createBy", userId);
            taskData.put("createTime", LocalDateTime.now());
            taskData.put("updateBy", userId);
            taskData.put("updateTime", LocalDateTime.now());
            taskData.put("delFlag", "0");
            taskData.put("status", String.valueOf(OaConstants.TASK_STATUS_UNASSIGN));
            taskData.put("readFlag", "0");

            String id = taskMapper.insertTask(taskData);

            cacheService.evictTaskListCache();

            log.info("Task created id={}, no={}, cost={}ms", id, taskNo, System.currentTimeMillis() - start);
            return id;

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    /**
     * 更新任务(分布式锁 + 缓存刷新)
     */
    @Transactional
    public void updateTask(String id, Map<String, Object> taskData, String userId) {
        long start = System.currentTimeMillis();

        String lockKey = OaConstants.LOCK_TASK_UPDATE + id;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            taskData.put("id", id);
            taskData.put("updateBy", userId);
            taskData.put("updateTime", LocalDateTime.now());
            taskMapper.updateTask(taskData);

            cacheService.evictTaskDetailCache(id);
            cacheService.evictTaskListCache();

            log.info("Task updated id={}, cost={}ms", id, System.currentTimeMillis() - start);

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    /**
     * 删除任务(逻辑删除 + 缓存刷新)
     */
    @Transactional
    public void deleteTask(String id, String userId) {
        long start = System.currentTimeMillis();

        String lockKey = OaConstants.LOCK_TASK_DELETE + id;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            taskMapper.deleteTaskByLogic(id);

            cacheService.evictTaskDetailCache(id);
            cacheService.evictTaskListCache();

            log.info("Task deleted id={}, cost={}ms", id, System.currentTimeMillis() - start);

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    /**
     * 更新任务状态
     */
    @Transactional
    public void updateTaskStatus(String id, Integer status) {
        long start = System.currentTimeMillis();

        taskMapper.updateTaskStatus(id, status);

        cacheService.evictTaskDetailCache(id);
        cacheService.evictTaskListCache();

        log.info("Task status updated id={}, status={}, cost={}ms", id, status, System.currentTimeMillis() - start);
    }
}

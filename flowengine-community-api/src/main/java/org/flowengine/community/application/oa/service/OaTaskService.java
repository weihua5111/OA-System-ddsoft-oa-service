package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;
import java.util.Map;

/**
 * OA任务服务接口
 * <p>
 * 架构约束：Application 层禁止直接引用 Infrastructure PO/Mapper 类型。
 * 所有方法签名仅使用 Map/Object/基本类型，PO 构造在内部完成。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskService {

    /**
     * 分页查询任务列表(多级缓存)
     */
    IPage<Map<String, Object>> findTaskPage(String keyword, Integer status, Integer priority,
                                    String joinType, List<String> searchUsers,
                                    String nodeId, String projectId, String userId,
                                    int pageNo, int pageSize);

    /**
     * 查询任务详情(多级缓存)
     */
    Map<String, Object> findTaskDetail(String id);

    /**
     * 统计任务数量
     */
    Map<String, Object> countTaskStat(String userId, String searchType, Integer priority,
                                     String joinType, String title, List<String> searchUsers);

    /**
     * 创建任务(分布式锁 + 缓存刷新)
     */
    String createTask(Map<String, Object> taskData, String userId);

    /**
     * 更新任务(分布式锁 + 缓存刷新)
     */
    void updateTask(String id, Map<String, Object> taskData, String userId);

    /**
     * 删除任务(逻辑删除 + 缓存刷新)
     */
    void deleteTask(String id, String userId);

    /**
     * 更新任务状态
     */
    void updateTaskStatus(String id, Integer status);

    // ========== Mapper Delegate（Application 层不直接依赖 Infrastructure PO） ==========

    /**
     * Mapper 委托接口
     * <p>
     * Application 层通过此接口访问数据库，不直接引用 Infrastructure Mapper/PO。
     * 实现类位于 Infrastructure 层，通过 Spring @Import 自动注入。
     * </p>
     */
    interface OaTaskMapperDelegate {
        IPage<Map<String, Object>> selectTaskPage(Page<?> page, String keyword, Integer status,
                Integer priority, String joinType, List<String> searchUsers,
                String nodeId, String projectId, String userId);
        Map<String, Object> selectTaskDetailById(String id);
        Map<String, Object> selectTaskCountStat(String userId, String searchType, Integer priority,
                String joinType, String title, List<String> searchUsers);
        String selectTaskSerialNo();
        String insertTask(Map<String, Object> data);
        void updateTask(Map<String, Object> data);
        void deleteTaskByLogic(String id);
        void updateTaskStatus(String id, Integer status);
    }
}

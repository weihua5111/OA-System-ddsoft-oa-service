package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.AsyncTask;

import java.util.Map;

/**
 * 异步任务仓储接口
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：异步任务的持久化操作，不包含业务逻辑
 */
public interface AsyncTaskRepository {

    /**
     * 插入异步任务
     * @param task 任务数据
     * @return 插入的记录数
     */
    int insert(Map<String, Object> task);

    /**
     * 更新任务进度
     * @param taskId 任务ID
     * @param processed 处理数量
     * @param failed 失败数量
     * @return 更新的记录数
     */
    int updateProgress(String taskId, int processed, int failed);

    /**
     * 更新任务状态
     * @param taskId 任务ID
     * @param status 状态
     * @return 更新的记录数
     */
    int updateStatus(String taskId, String status);

    /**
     * 更新任务错误信息
     * @param taskId 任务ID
     * @param errorMsg 错误信息
     * @return 更新的记录数
     */
    int updateErrorMsg(String taskId, String errorMsg);

    /**
     * 根据任务ID查询任务
     * @param taskId 任务ID
     * @return 任务数据
     */
    Map<String, Object> selectByTaskId(String taskId);

    /**
     * 清理过期任务（30 天前已完成）。
     *
     * @return 删除行数
     */
    int cleanExpired();

    /**
     * 按任务ID查询领域模型（字段与 PO 严格一致，供 Controller 直接序列化）。
     */
    AsyncTask findTask(String taskId);
}

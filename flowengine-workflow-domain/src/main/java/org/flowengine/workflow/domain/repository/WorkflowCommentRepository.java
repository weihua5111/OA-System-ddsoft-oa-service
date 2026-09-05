package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.WorkflowComment;

import java.util.List;
import java.util.Optional;

/**
 * 流程评论仓储接口
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 职责：定义流程评论的数据访问接口
 */
public interface WorkflowCommentRepository {

    /**
     * 保存评论
     */
    WorkflowComment save(WorkflowComment comment);

    /**
     * 根据ID查找评论
     */
    Optional<WorkflowComment> findById(String commentId);

    /**
     * 根据实例ID查找评论列表
     */
    List<WorkflowComment> findByInstId(String instId);

    /**
     * 根据主贴ID查找回复列表
     */
    List<WorkflowComment> findByPid(String pid);

    /**
     * 查找实例的主评论列表
     */
    List<WorkflowComment> findMainCommentsByInstId(String instId);

    /**
     * 删除评论
     */
    void delete(String commentId);

    /**
     * 根据实例ID删除所有评论
     */
    void deleteByInstId(String instId);
}
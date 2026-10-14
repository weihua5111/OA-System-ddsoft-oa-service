package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.workflow.WorkflowBookmark;

import java.util.List;

/**
 * 书签仓储接口（DDD 端口）
 * <p>
 * 封装 fe_workflow_bookmark 表的读写，应用层通过此接口管理书签，不直接依赖 Mapper/PO。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface WorkflowBookmarkRepository {

    /**
     * 根据用户 ID 查询书签列表
     *
     * @param userId 用户 ID
     * @return 书签列表
     */
    List<WorkflowBookmark> selectByUserId(Long userId);

    /**
     * 根据主键查询书签
     *
     * @param id 主键
     * @return 书签；无记录返回 null
     */
    WorkflowBookmark selectById(Long id);

    /**
     * 新增书签
     *
     * @param bookmark 书签领域模型
     * @return 受影响行数
     */
    int insert(WorkflowBookmark bookmark);

    /**
     * 根据主键更新书签
     *
     * @param bookmark 书签领域模型
     * @return 受影响行数
     */
    int updateById(WorkflowBookmark bookmark);

    /**
     * 检查书签是否存在
     *
     * @return 命中条数
     */
    int countByUserAndTarget(Long userId, String instId, String procId);
}

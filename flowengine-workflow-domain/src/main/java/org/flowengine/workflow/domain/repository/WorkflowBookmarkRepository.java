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

    /**
     * 根据流程实例ID + 用户ID查询书签列表（创建时间倒序）。
     * <p>
     * 20261014-A0-2 第 6 批追加：等价转发 {@code WorkflowBookmarkMapper.selectByInstIdAndUserId}
     * 自定义 SQL，{@code del_flag} 可见性与 {@code ORDER BY create_time DESC} 逐字保留。
     *
     * @param instId 流程实例ID
     * @param userId 用户ID
     * @return 书签列表；未命中返回空列表
     */
    List<WorkflowBookmark> selectByInstIdAndUserId(String instId, Long userId);

    /**
     * 按主键删除书签（MyBatis-Plus deleteById 语义，物理删除）。
     * <p>
     * 20261014-A0-2 第 6 批追加：等价替换原 WorkflowRelatedDataService.deleteBookmark 里的
     * {@code bookmarkMapper.deleteById(id)}。
     * <p>
     * <b>存量缺陷（不在本次迁移中修复）</b>：物理删除与表上既有的 {@code del_flag} 软删除列并存。
     * 原调用点本就如此，此处保持等价。
     *
     * @param id 主键
     * @return 受影响行数
     */
    int deleteById(Long id);

    /**
     * 新增书签并返回带回填主键的实例。
     * <p>
     * 20261014-A0-2 第 6 批追加：等价替换原 WorkflowRelatedDataService.addBookmark 里的
     * {@code bookmarkMapper.insert(bookmark); return bookmark.getId();}——MyBatis-Plus ASSIGN_ID
     * 把生成的主键回填到 PO 上，但既有 {@link #insert(WorkflowBookmark)} 只回传受影响行数，
     * 调用方拿不到主键，故单列一个返回实体的重载。SQL 语义与 {@link #insert(WorkflowBookmark)} 完全一致。
     *
     * @param bookmark 书签领域模型（id 允许为 null，由存储端生成）
     * @return 保存后的书签（含回填的主键 id）
     */
    WorkflowBookmark insertAndReturn(WorkflowBookmark bookmark);
}

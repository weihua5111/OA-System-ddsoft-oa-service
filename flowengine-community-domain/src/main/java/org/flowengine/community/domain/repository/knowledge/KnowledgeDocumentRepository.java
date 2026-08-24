package org.flowengine.community.domain.repository.knowledge;

import org.flowengine.community.domain.model.knowledge.aggregate.KnowledgeDocument;

import java.util.List;
import java.util.Optional;

/**
 * 知识文档仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface KnowledgeDocumentRepository {

    /**
     * 根据ID查询文档
     *
     * @param id 文档ID
     * @return 文档
     */
    Optional<KnowledgeDocument> findById(Long id);

    /**
     * 根据分类ID查询文档列表
     *
     * @param classId 分类ID
     * @return 文档列表
     */
    List<KnowledgeDocument> findByClassId(Long classId);

    /**
     * 根据栏目ID查询文档列表
     *
     * @param columnId 栏目ID
     * @return 文档列表
     */
    List<KnowledgeDocument> findByColumnId(Long columnId);

    /**
     * 根据作者ID查询文档列表
     *
     * @param authorId 作者ID
     * @param pageNo   页码
     * @param pageSize 每页数量
     * @return 文档列表
     */
    List<KnowledgeDocument> findByAuthorId(Long authorId, int pageNo, int pageSize);

    /**
     * 分页查询文档列表
     *
     * @param keyword  关键词
     * @param columnId 栏目ID
     * @param classId  分类ID
     * @param pageNo   页码
     * @param pageSize 每页数量
     * @return 文档列表
     */
    List<KnowledgeDocument> findList(String keyword, Long columnId, Long classId, int pageNo, int pageSize);

    /**
     * 统计文档数量
     *
     * @param keyword  关键词
     * @param columnId 栏目ID
     * @param classId  分类ID
     * @return 数量
     */
    int count(String keyword, Long columnId, Long classId);

    /**
     * 保存文档
     *
     * @param document 文档
     * @return 保存后的文档
     */
    KnowledgeDocument save(KnowledgeDocument document);

    /**
     * 更新文档
     *
     * @param document 文档
     * @return 更新后的文档
     */
    KnowledgeDocument update(KnowledgeDocument document);

    /**
     * 根据ID删除文档（逻辑删除）
     *
     * @param id       文档ID
     * @param updateBy 更新人
     */
    void deleteById(Long id, String updateBy);

    /**
     * 批量删除文档（逻辑删除）
     *
     * @param ids      文档ID列表
     * @param updateBy 更新人
     * @return 删除数量
     */
    int batchDelete(List<Long> ids, String updateBy);

    /**
     * 增量更新浏览数
     *
     * @param id 文档ID
     */
    void incrementViewCount(Long id);

    /**
     * 增量更新点赞数
     *
     * @param id 文档ID
     */
    void incrementLikeCount(Long id);

    /**
     * 增量减少点赞数
     *
     * @param id 文档ID
     */
    void decrementLikeCount(Long id);

    /**
     * 增量更新收藏数
     *
     * @param id 文档ID
     */
    void incrementCollectCount(Long id);

    /**
     * 增量减少收藏数
     *
     * @param id 文档ID
     */
    void decrementCollectCount(Long id);

    /**
     * 检查用户是否有文档访问权限
     *
     * @param documentId 文档ID
     * @param userId      用户ID
     * @return 是否有权限
     */
    boolean hasAccessPermission(Long documentId, String userId);

    /**
     * 检查用户是否有文档编辑权限
     *
     * @param documentId 文档ID
     * @param userId      用户ID
     * @return 是否有权限
     */
    boolean hasEditPermission(Long documentId, String userId);
}
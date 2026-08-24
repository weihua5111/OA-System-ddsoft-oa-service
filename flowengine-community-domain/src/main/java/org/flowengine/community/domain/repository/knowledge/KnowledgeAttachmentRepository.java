package org.flowengine.community.domain.repository.knowledge;

import org.flowengine.community.domain.model.knowledge.aggregate.KnowledgeAttachment;

import java.util.List;
import java.util.Optional;

/**
 * 知识附件仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface KnowledgeAttachmentRepository {

    /**
     * 根据ID查询附件
     *
     * @param id 附件ID
     * @return 附件
     */
    Optional<KnowledgeAttachment> findById(Long id);

    /**
     * 根据文档ID查询附件列表
     *
     * @param documentId 文档ID
     * @return 附件列表
     */
    List<KnowledgeAttachment> findByDocumentId(Long documentId);

    /**
     * 根据文档ID和附件类型查询附件列表
     *
     * @param documentId 文档ID
     * @param type        附件类型
     * @return 附件列表
     */
    List<KnowledgeAttachment> findByDocumentIdAndType(Long documentId, Integer type);

    /**
     * 分页查询附件列表
     *
     * @param documentId  文档ID
     * @param keyword      关键词
     * @param pageNo       页码
     * @param pageSize     每页数量
     * @return 附件列表
     */
    List<KnowledgeAttachment> findList(Long documentId, String keyword, int pageNo, int pageSize);

    /**
     * 统计附件数量
     *
     * @param documentId 文档ID
     * @param keyword     关键词
     * @return 数量
     */
    int count(Long documentId, String keyword);

    /**
     * 保存附件
     *
     * @param attachment 附件
     * @return 保存后的附件
     */
    KnowledgeAttachment save(KnowledgeAttachment attachment);

    /**
     * 批量保存附件
     *
     * @param attachments 附件列表
     * @return 保存数量
     */
    int batchSave(List<KnowledgeAttachment> attachments);

    /**
     * 更新附件
     *
     * @param attachment 附件
     * @return 更新后的附件
     */
    KnowledgeAttachment update(KnowledgeAttachment attachment);

    /**
     * 根据ID删除附件（逻辑删除）
     *
     * @param id       附件ID
     * @param updateBy 更新人
     */
    void deleteById(Long id, String updateBy);

    /**
     * 根据文档ID删除所有附件（逻辑删除）
     *
     * @param documentId 文档ID
     * @param updateBy   更新人
     * @return 删除数量
     */
    int deleteByDocumentId(Long documentId, String updateBy);

    /**
     * 批量删除附件（逻辑删除）
     *
     * @param ids      附件ID列表
     * @param updateBy 更新人
     * @return 删除数量
     */
    int batchDelete(List<Long> ids, String updateBy);

    /**
     * 根据文档ID统计附件数量
     *
     * @param documentId 文档ID
     * @return 附件数量
     */
    int countByDocumentId(Long documentId);

    /**
     * 根据文档ID统计附件总大小
     *
     * @param documentId 文档ID
     * @return 附件总大小（字节）
     */
    long sumFileSizeByDocumentId(Long documentId);
}
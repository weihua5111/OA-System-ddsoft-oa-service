package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.KnowledgeAttachmentPO;

import java.util.List;

/**
 * 知识附件Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface KnowledgeAttachmentMapper extends BaseMapper<KnowledgeAttachmentPO> {

    /**
     * 根据文档ID查询附件列表
     */
    List<KnowledgeAttachmentPO> selectByDocumentId(@Param("documentId") Long documentId);

    /**
     * 根据文档ID和类型查询附件列表
     */
    List<KnowledgeAttachmentPO> selectByDocumentIdAndType(@Param("documentId") Long documentId, @Param("type") Integer type);

    /**
     * 统计文档附件数量
     */
    int countByDocumentId(@Param("documentId") Long documentId);

    /**
     * 统计文档附件总大小
     */
    Long sumFileSizeByDocumentId(@Param("documentId") Long documentId);

    /**
     * 根据文档ID删除附件（软删除）
     */
    int deleteByDocumentId(@Param("documentId") Long documentId, @Param("updateBy") String updateBy);
}

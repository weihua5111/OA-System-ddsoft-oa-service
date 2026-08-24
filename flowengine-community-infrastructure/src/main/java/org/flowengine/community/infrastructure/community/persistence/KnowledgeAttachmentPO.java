package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 知识附件PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("qs_knowledge_attachment")
public class KnowledgeAttachmentPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableField("document_id")
    private Long documentId;

    @TableField("file_name")
    private String fileName;

    @TableField("file_url")
    private String fileUrl;

    @TableField("file_size")
    private Long fileSize;

    @TableField("file_type")
    private String fileType;

    @TableField("type")
    private Integer type;

    @TableField("sort")
    private Integer sort;
}

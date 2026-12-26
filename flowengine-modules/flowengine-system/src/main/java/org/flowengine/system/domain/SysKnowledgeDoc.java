package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.io.Serial; import java.io.Serializable; import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
@Data @TableName(value = "sys_knowledge_doc", autoResultMap = true)
public class SysKnowledgeDoc implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="doc_id",type=IdType.AUTO) private Long docId; private String tenantId; private String title; private String source;
    private String content; private Integer version; private String status; @TableField(typeHandler = JsonbTypeHandler.class) private String aclJson; private String owner;
    private LocalDateTime publishedAt; private LocalDateTime expiresAt; private Integer rolledBackFrom; private LocalDateTime createdAt; private LocalDateTime updatedAt;
}

package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.io.Serial; import java.io.Serializable; import java.time.LocalDateTime;
@Data @TableName("sys_knowledge_chunk")
public class SysKnowledgeChunk implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="chunk_id",type=IdType.AUTO) private Long chunkId; private String tenantId; private Long docId; private Integer chunkNo;
    private String text; private Integer tokens; private String keywordTerms; private String vectorHash; private String embeddingJson; private LocalDateTime createdAt;
}

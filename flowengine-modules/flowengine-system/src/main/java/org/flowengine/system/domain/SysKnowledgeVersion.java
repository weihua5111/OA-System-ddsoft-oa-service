package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.io.Serial; import java.io.Serializable; import java.time.LocalDateTime;
@Data @TableName("sys_knowledge_version")
public class SysKnowledgeVersion implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="version_id",type=IdType.AUTO) private Long versionId; private String tenantId; private Long docId; private Integer version;
    private String title; private String content; private String aclJson; private String status; private LocalDateTime createdAt;
}

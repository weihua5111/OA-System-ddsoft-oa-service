package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.io.Serial; import java.io.Serializable; import java.time.LocalDateTime;
@Data @TableName("sys_memory_audit")
public class SysMemoryAudit implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="audit_id",type=IdType.AUTO) private Long auditId; private String tenantId; private Long memoryId; private String action; private Long actor; private String detail; private LocalDateTime createdAt;
}

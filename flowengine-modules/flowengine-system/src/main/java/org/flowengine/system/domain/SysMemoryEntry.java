package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.io.Serial; import java.io.Serializable; import java.math.BigDecimal; import java.time.LocalDateTime;
@Data @TableName("sys_memory_entry")
public class SysMemoryEntry implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="memory_id",type=IdType.AUTO) private Long memoryId; private String tenantId; private String memoryType;
    private String subjectId; private String memoryKey; private String content; private String summary;
    private BigDecimal confidence; private String source; private Integer version; private String status;
    private LocalDateTime expiresAt; private LocalDateTime createdAt; private LocalDateTime updatedAt;
}

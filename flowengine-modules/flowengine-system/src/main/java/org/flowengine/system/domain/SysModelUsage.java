package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.io.Serial; import java.io.Serializable; import java.math.BigDecimal; import java.time.LocalDateTime;
@Data @TableName("sys_model_usage")
public class SysModelUsage implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="usage_id",type=IdType.AUTO) private Long usageId; private String tenantId; private String endpointCode; private String agentCode; private Long taskId;
    private Integer promptTokens; private Integer completionTokens; private BigDecimal cost; private String status; private Long latencyMs; private String correlationId; private LocalDateTime createdAt;
}

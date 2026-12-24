package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.io.Serial; import java.io.Serializable; import java.math.BigDecimal; import java.time.LocalDateTime;
@Data @TableName("sys_model_endpoint")
public class SysModelEndpoint implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="endpoint_id",type=IdType.AUTO) private Long endpointId; private String tenantId; private String code; private String provider; private String model;
    private String capabilities; private Integer priority; private String status; private String apiKeyRef; private String dataRegion; private Integer quotaTokens; private BigDecimal costPer1k; private LocalDateTime createdAt;
}

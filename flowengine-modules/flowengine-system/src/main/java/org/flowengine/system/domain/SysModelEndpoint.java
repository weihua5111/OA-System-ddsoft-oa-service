package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.io.Serial; import java.io.Serializable; import java.math.BigDecimal; import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
@Data @TableName(value = "sys_model_endpoint", autoResultMap = true)
public class SysModelEndpoint implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="endpoint_id",type=IdType.AUTO) private Long endpointId; private String tenantId; private String code; private String provider; private String model;
    @TableField(typeHandler = JsonbTypeHandler.class) private String capabilities; private Integer priority; private Integer weight; private String status; private String apiKeyRef; private String baseUrl; private String dataRegion; private Integer quotaTokens; @TableField("cost_per_1k") private BigDecimal costPer1k; private LocalDateTime createdAt;
}

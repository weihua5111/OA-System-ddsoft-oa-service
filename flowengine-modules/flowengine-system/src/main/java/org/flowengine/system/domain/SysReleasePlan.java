package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("sys_release_plan")
public class SysReleasePlan implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="plan_id",type=IdType.AUTO) private Long planId;
    private String tenantId;
    private String targetType;
    private String targetCode;
    private String baselineVersion;
    private String candidateVersion;
    private String status;
    private Integer shadowPercent;
    private Integer grayPercent;
    private String baselineMetrics;
    private String candidateMetrics;
    private BigDecimal autoRollbackThreshold;
    private LocalDateTime rollbackDueAt;
    private String rolledBackReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}


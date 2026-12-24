package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("sys_eval_suite")
public class SysEvalSuite implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="suite_id",type=IdType.AUTO) private Long suiteId;
    private String tenantId;
    private String code;
    private String name;
    private String targetType;
    private String targetVersion;
    private String casesJson;
    private BigDecimal gateThreshold;
    private LocalDateTime createdAt;
}


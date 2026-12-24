package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data @TableName("sys_eval_run")
public class SysEvalRun implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="run_id",type=IdType.AUTO) private Long runId;
    private String tenantId;
    private String suiteCode;
    private String targetType;
    private String targetVersion;
    private String status;
    private BigDecimal score;
    private Boolean gatePassed;
    private String reportJson;
    private String failuresJson;
    private String traceRef;
    private Long replayOf;
    private LocalDateTime createdAt;
}


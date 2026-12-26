package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
@Data @TableName(value = "sys_eval_run", autoResultMap = true)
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
    @TableField(typeHandler = JsonbTypeHandler.class) private String reportJson;
    @TableField(typeHandler = JsonbTypeHandler.class) private String failuresJson;
    private String traceRef;
    private Long replayOf;
    private LocalDateTime createdAt;
}


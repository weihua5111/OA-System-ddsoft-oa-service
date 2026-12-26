package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
@Data @TableName(value = "sys_evolution_proposal", autoResultMap = true)
public class SysEvolutionProposal implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="proposal_id",type=IdType.AUTO) private Long proposalId;
    private String tenantId;
    private String targetType;
    private String targetCode;
    @TableField(typeHandler = JsonbTypeHandler.class) private String proposalJson;
    private Long evalRunId;
    private Boolean securityPolicyTouched;
    private String status;
    private Long approver;
    private String rejectReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}


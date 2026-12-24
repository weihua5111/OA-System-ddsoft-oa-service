package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** Action 调用审计与 request_key 幂等记录（D1-03-01 / D1-03-02）。 */
@Data
@TableName("sys_action_invocation")
public class SysActionInvocation implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "invocation_id", type = IdType.AUTO)
    private Long invocationId;
    private String tenantId;
    private String requestKey;
    private String actionCode;
    private String version;
    private String risk;
    private String caller;
    private Boolean agentAllowed;
    private String status;
    private String paramsDigest;
    private String resultDigest;
    private Integer durationMs;
    private String errorMessage;
    private String traceId;
    private LocalDateTime createdAt;
}

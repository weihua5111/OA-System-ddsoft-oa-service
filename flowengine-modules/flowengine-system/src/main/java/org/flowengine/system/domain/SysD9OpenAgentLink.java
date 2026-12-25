package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 外部 Agent 的 MCP/A2A 接入策略，限定动作白名单与每分钟配额。 */
@Data
@TableName("sys_d9_open_agent_link")
public class SysD9OpenAgentLink implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String protocol;
    private String agentId;
    private String allowedActions;
    private Integer quotaPerMin;
    private String status;
    private LocalDateTime createdAt;
}

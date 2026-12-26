package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

/** Agent OS 死信。 */
@Data
@TableName(value = "sys_agent_os_dead_letter", autoResultMap = true)
public class SysAgentOsDeadLetter implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "dead_id", type = IdType.AUTO)
    private Long deadId;
    private String tenantId;
    private Long taskId;
    private Long stepId;
    private String reason;
    private Integer attempts;
    @TableField(typeHandler = JsonbTypeHandler.class) private String payloadJson;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime replayedAt;
}

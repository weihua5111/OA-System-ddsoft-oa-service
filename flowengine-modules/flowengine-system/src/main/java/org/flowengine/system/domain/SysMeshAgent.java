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

@Data @TableName(value = "sys_mesh_agent", autoResultMap = true)
public class SysMeshAgent implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value = "agent_id", type = IdType.AUTO) private Long agentId;
    private String tenantId; private String code; private String name;
    @TableField(typeHandler = JsonbTypeHandler.class) private String capabilities; @TableField(typeHandler = JsonbTypeHandler.class) private String permissions; private String owner;
    private String status; private String version; private LocalDateTime createdAt;
}

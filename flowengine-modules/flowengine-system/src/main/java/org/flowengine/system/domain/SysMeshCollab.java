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

@Data @TableName(value = "sys_mesh_collab", autoResultMap = true)
public class SysMeshCollab implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value = "collab_id", type = IdType.AUTO) private Long collabId;
    private String tenantId; private String scenario; private String goal; private String status;
    private String initiatorAgent; private String currentAgent; @TableField(typeHandler = JsonbTypeHandler.class) private String blackboardJson;
    private Integer version; private Integer hops; private Integer maxHops; @TableField(typeHandler = JsonbTypeHandler.class) private String pathJson;
    @TableField(typeHandler = JsonbTypeHandler.class) private String resultJson; private String escalation; private String correlationId;
    private LocalDateTime createdAt; private LocalDateTime updatedAt;
}

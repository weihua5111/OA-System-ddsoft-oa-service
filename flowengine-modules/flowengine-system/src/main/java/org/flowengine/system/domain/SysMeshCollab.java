package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data @TableName("sys_mesh_collab")
public class SysMeshCollab implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value = "collab_id", type = IdType.AUTO) private Long collabId;
    private String tenantId; private String scenario; private String goal; private String status;
    private String initiatorAgent; private String currentAgent; private String blackboardJson;
    private Integer version; private Integer hops; private Integer maxHops; private String pathJson;
    private String resultJson; private String escalation; private String correlationId;
    private LocalDateTime createdAt; private LocalDateTime updatedAt;
}

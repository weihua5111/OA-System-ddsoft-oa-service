package org.flowengine.system.domain;
import com.baomidou.mybatisplus.annotation.*; import lombok.Data; import java.io.Serial; import java.io.Serializable; import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
@Data @TableName(value = "sys_ui_schema_view", autoResultMap = true)
public class SysUiSchemaView implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value="view_id",type=IdType.AUTO) private Long viewId; private String tenantId; private String name; @TableField(typeHandler = JsonbTypeHandler.class) private String schemaJson;
    private Integer version; private String status; private Long owner; private Boolean pinned; private String shareToken; @TableField(typeHandler = JsonbTypeHandler.class) private String shareAclJson;
    private LocalDateTime shareExpiresAt; private Boolean invalidated; private String fallbackRoute; private LocalDateTime createdAt; private LocalDateTime updatedAt;
}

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

@Data @TableName(value = "sys_digital_employee", autoResultMap = true)
public class SysDigitalEmployee implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value = "employee_id", type = IdType.AUTO) private Long employeeId;
    private String tenantId; private String code; private String name; private String owner;
    private String version; private String status; @TableField(typeHandler = JsonbTypeHandler.class) private String manifestJson; @TableField(typeHandler = JsonbTypeHandler.class) private String previousManifestJson;
    private String previousVersion; @TableField(typeHandler = JsonbTypeHandler.class) private String kpisJson; private String evalSuite; @TableField(typeHandler = JsonbTypeHandler.class) private String permissionsJson;
    @TableField(typeHandler = JsonbTypeHandler.class) private String budgetJson; private String rollbackVersion; private Long createdBy;
    private LocalDateTime createdAt; private LocalDateTime updatedAt;
}

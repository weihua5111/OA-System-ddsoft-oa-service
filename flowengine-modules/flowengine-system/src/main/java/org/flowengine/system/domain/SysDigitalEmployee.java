package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data @TableName("sys_digital_employee")
public class SysDigitalEmployee implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value = "employee_id", type = IdType.AUTO) private Long employeeId;
    private String tenantId; private String code; private String name; private String owner;
    private String version; private String status; private String manifestJson; private String previousManifestJson;
    private String previousVersion; private String kpisJson; private String evalSuite; private String permissionsJson;
    private String budgetJson; private String rollbackVersion; private Long createdBy;
    private LocalDateTime createdAt; private LocalDateTime updatedAt;
}

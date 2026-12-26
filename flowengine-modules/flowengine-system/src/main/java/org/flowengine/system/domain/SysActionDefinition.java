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

/** Action Manifest 版本化注册定义（D1-03-01）。 */
@Data
@TableName(value = "sys_action_definition", autoResultMap = true)
public class SysActionDefinition implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "definition_id", type = IdType.AUTO)
    private Long definitionId;
    private String tenantId;
    private String actionCode;
    private String version;
    private String objectType;
    private String displayName;
    private String risk;
    @TableField(typeHandler = JsonbTypeHandler.class) private String manifestJson;
    private String checksum;
    private String status;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime activatedAt;
}

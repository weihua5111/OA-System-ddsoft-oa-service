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

/** 本体元模型定义（ObjectType/Action/Event/Policy/Metric/Rule）。 */
@Data
@TableName(value = "sys_ontology_definition", autoResultMap = true)
public class SysOntologyDefinition implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "definition_id", type = IdType.AUTO)
    private Long definitionId;
    private String tenantId;
    private String kind;
    private String code;
    private String version;
    private String displayName;
    private String status;
    @TableField(typeHandler = JsonbTypeHandler.class) private String schemaJson;
    private String checksum;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime activatedAt;
}
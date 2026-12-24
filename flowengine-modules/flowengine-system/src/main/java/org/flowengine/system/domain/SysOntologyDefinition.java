package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 本体元模型定义（ObjectType/Action/Event/Policy/Metric/Rule）。 */
@Data
@TableName("sys_ontology_definition")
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
    private String schemaJson;
    private String checksum;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime activatedAt;
}
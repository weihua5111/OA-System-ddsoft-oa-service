package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** D3-01-01 Workflow 模型治理：一步一行的受控模型定义与旧流程渲染快照。 */
@Data
@TableName("sys_d3_workflow_model")
public class SysD3WorkflowModel implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String modelKey;
    private String modelName;
    private Integer version;
    private String status;
    private String origin;
    private String formKey;
    private String modelJson;
    private String stepsJson;
    private String variablesJson;
    private String modelEditorJson;
    private String modelSvgXml;
    private String formJson;
    private String requestKey;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

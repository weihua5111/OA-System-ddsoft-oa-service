package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** D3-01-02 Workflow 实例受控状态机记录。 */
@Data
@TableName("sys_d3_workflow_instance")
public class SysD3WorkflowInstance implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String instanceKey;
    private String modelKey;
    private String title;
    private String status;
    private Long starterId;
    private Long currentAssignee;
    private String lastComment;
    private String nodesJson;
    private String flowSvgXml;
    private String printJson;
    private String requestKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

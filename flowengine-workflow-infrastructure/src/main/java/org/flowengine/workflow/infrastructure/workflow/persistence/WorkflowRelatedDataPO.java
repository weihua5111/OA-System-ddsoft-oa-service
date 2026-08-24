package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 关联数据持久化对象 - 对应 fe_workflow_related_data 表
 */
@Data
@TableName("fe_workflow_related_data")
public class WorkflowRelatedDataPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程实例ID */
    private String instId;

    /** 步骤ID */
    private String stepId;

    /** 数据类型: FLOW/BOOKMARK/ATTACHMENT/OTHER */
    private String dataType;

    /** 数据键 */
    private String dataKey;

    /** 数据值(JSON) */
    private String dataValue;

    /** 创建人 */
    private Long createUser;

    /** 创建时间 */
    private LocalDateTime createTime;
}

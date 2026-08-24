package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程模型操作日志持久化对象 - 对应 fe_wf_model_op_log 表
 */
@Data
@TableName("fe_wf_model_op_log")
public class ModelOpLogPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 模型ID */
    @TableField("model_id")
    private Long modelId;

    /** 模型Key */
    @TableField("model_key")
    private String modelKey;

    /** 模型名称 */
    @TableField("model_name")
    private String modelName;

    /** 操作类型: delete-删除, restore-恢复, purge-彻底删除, deploy-发布, undeploy-取消发布 */
    @TableField("operation")
    private String operation;

    /** 操作人ID */
    @TableField("operator_id")
    private Long operatorId;

    /** 操作人姓名 */
    @TableField("operator_name")
    private String operatorName;

    /** 操作人IP */
    @TableField("operate_ip")
    private String operateIp;

    /** 操作时间 */
    @TableField("operate_time")
    private LocalDateTime operateTime;

    /** 备注 */
    @TableField("remark")
    private String remark;
}

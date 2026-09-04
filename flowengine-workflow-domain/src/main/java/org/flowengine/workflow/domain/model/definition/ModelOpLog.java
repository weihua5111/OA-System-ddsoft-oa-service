package org.flowengine.workflow.domain.model.definition;

import lombok.Data;
import lombok.Builder;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程模型操作日志领域模型
 *
 * 开发时间：2026-09-04
 * 职责：模型操作日志的核心领域对象，映射 fe_wf_model_op_log 表的业务字段
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ModelOpLog {

    /** 主键ID */
    private Long id;

    /** 模型ID */
    private Long modelId;

    /** 模型Key */
    private String modelKey;

    /** 模型名称 */
    private String modelName;

    /** 操作类型: delete/restore/purge/deploy/undeploy */
    private String operation;

    /** 操作人ID */
    private Long operatorId;

    /** 操作人姓名 */
    private String operatorName;

    /** 操作人IP */
    private String operateIp;

    /** 操作时间 */
    private LocalDateTime operateTime;

    /** 备注 */
    private String remark;
}

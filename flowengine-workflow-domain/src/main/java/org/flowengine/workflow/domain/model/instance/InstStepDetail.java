package org.flowengine.workflow.domain.model.instance;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程实例步骤明细（领域模型，只读子集）。
 *
 * <p>对应 fe_wf_inst_step 表中「某实例的全部步骤行」的展示字段，
 * 由 {@link org.flowengine.workflow.domain.repository.InstStepQueryRepository} 端口返回，
 * 隔断 application 层对 infrastructure 的 InstStepPO/InstStepMapper 依赖
 * （与 {@link InstStepBrief} 同源的只读模型，后者只承载"当前待办步骤摘要"三字段）。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
public class InstStepDetail {

    /** 实例ID */
    private String instId;

    /** 步骤ID */
    private String stepId;

    /** 步骤名称 */
    private String stepName;

    /** 办理人 */
    private String dealUser;

    /** 接收时间 */
    private LocalDateTime receiveTime;

    /** 办理时间（为空表示待办） */
    private LocalDateTime dealTime;
}

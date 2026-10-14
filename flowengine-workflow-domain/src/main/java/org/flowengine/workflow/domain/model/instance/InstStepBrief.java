package org.flowengine.workflow.domain.model.instance;

import lombok.Data;

/**
 * 流程实例当前步骤摘要（领域模型，只读子集）。
 *
 * <p>对应 fe_wf_inst_step 表中「每个实例当前待办步骤」的三个展示字段
 * （inst_id / step_name / curhandler），由 InstStepQueryRepository 端口返回，
 * 隔断 application 层对 infrastructure 的 InstStepPO/InstStepMapper 依赖。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
public class InstStepBrief {

    /** 实例ID */
    private String instId;

    /** 步骤名称 */
    private String stepName;

    /** 当前办理人（多人用逗号分隔；SQL 侧 COALESCE 后可能为空串） */
    private String curhandler;
}

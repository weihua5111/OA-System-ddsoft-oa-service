package org.flowengine.workflow.domain.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 编辑器组建设置领域模型（对应 fe_wf_stepsetting_ueditor 表）。
 *
 * <p>20261014-A0-2 第 6 批新增：InstinfoUeditorService 从直连 infrastructure
 * StepsettingUeditorMapper/StepsettingUeditorPO 改为走
 * {@code StepsettingUeditorRepository} 端口后，PO 不再出 infrastructure。
 * 字段与 {@code StepsettingUeditorPO} 逐字同名同序（含 required / sort），
 * 因为 {@code getStepsettingUeditor} 的返回值会被 Controller 转 VO 交给前端，
 * 改名即破坏 JSON 契约。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StepsettingUeditor {

    /** 主键 */
    private Long id;

    /** 流程ID */
    private String procId;

    /** 步骤ID */
    private String stepId;

    /** 表单编辑器ID */
    private String formEditorId;

    /** 编辑器类型 */
    private String editorType;

    /** 是否必填: 0-否, 1-是 */
    private Integer required;

    /** 排序 */
    private Integer sort;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}

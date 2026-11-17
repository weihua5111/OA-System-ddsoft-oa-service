package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 专家本人评审任务投影（契约 06 卷 §6.6，附录 A ExpertAssignment）。
 * 20261117-chenweihua：仅本人参与的评标；role 转文案（主任委员/评委）；method 转中文办法名；
 * avoidHint 只提示需回避，不暴露关联供应商。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class ExpertAssignment {

    private String evaluationId;
    private String projectName;
    private String lotTitle;
    private String method;
    private String role;
    private String status;
    private Integer scored = 0;
    private Integer totalBids = 0;
    private String report;
    private Integer deviations = 0;
    private String avoidHint;
}
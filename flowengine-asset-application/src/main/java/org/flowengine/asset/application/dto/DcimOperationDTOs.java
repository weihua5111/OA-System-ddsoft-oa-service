package org.flowengine.asset.application.dto;

/** DCIM 业务动作入参集中定义。record 明确字段契约，避免 Controller 里散落的 Map 取值。 */
public final class DcimOperationDTOs {

    private DcimOperationDTOs() {
    }

    /** 设备状态流转：目标状态与原因。 */
    public record TransitionDTO(String toStatus, String reason) {
    }

    /** 告警派单：指派处理人。 */
    public record AssignDTO(String assignee) {
    }

    /** 告警关闭：关闭说明。 */
    public record CloseDTO(String closeRemark) {
    }

    /** 变更提交：写入 BPMN 流程实例 ID。 */
    public record SubmitDTO(String bpmnInstanceId) {
    }

    /** 带外执行：登记执行结果说明，网关未接入时标注待接入。 */
    public record ExecuteDTO(String execResult) {
    }

    /** 双人复核：复核结论、复核人与说明。 */
    public record ReviewDTO(String status, String reviewer, String reviewRemark) {
    }

    /** 访客审批：审批结论。 */
    public record ApproveDTO(String approvalStatus) {
    }

    /** 访客进出：进出状态。 */
    public record AccessDTO(String accessStatus) {
    }

    /** 发现差异确认：是否确认落库。 */
    public record DiffConfirmDTO(Boolean confirmed) {
    }
}

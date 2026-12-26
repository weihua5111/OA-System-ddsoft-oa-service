package org.flowengine.audit.application.dto;

import java.time.LocalDate;

/** 冲突豁免入参：必须有豁免期限与审批人。 */
public record ConflictWaiveCmd(String waiveReason, String waiveApprover, LocalDate waiveDeadline) {
}

package org.flowengine.audit.application.dto;

/**
 * CSA 复核入参：approved=true 复核通过，false 退回修改。
 */
public record CsaReviewCmd(
        Boolean approved,
        String comment
) {
}

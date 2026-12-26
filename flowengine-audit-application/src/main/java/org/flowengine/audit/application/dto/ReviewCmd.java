package org.flowengine.audit.application.dto;

/**
 * 三级复核入参：stage 1/2/3，opinion 复核意见。
 */
public record ReviewCmd(Integer stage, String opinion) {
}

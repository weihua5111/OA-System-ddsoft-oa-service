package org.flowengine.oaproject.task.application.dto;

/**
 * 一键督办入参（B-P2-01）
 *
 * @param comment 督办意见
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskRiskUrgeDTO(
        String comment
) {
}
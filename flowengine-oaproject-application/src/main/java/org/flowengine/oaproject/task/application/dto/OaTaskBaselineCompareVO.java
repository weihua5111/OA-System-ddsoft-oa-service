package org.flowengine.oaproject.task.application.dto;

/**
 * 基线对比结果（B-P2-05）
 *
 * @param baseId    基准基线ID
 * @param baseName  基准基线名称
 * @param targetId  对比基线ID
 * @param targetName 对比基线名称
 * @param taskId    发生差异的任务ID
 * @param taskNo    任务流水号
 * @param title     任务标题
 * @param field     差异字段（planStart/planEnd/progress/status）
 * @param baseValue 基准值
 * @param targetValue 对比值
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskBaselineCompareVO(
        Long baseId,
        String baseName,
        Long targetId,
        String targetName,
        Long taskId,
        String taskNo,
        String title,
        String field,
        String baseValue,
        String targetValue
) {
}
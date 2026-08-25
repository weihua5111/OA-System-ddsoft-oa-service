package org.flowengine.oaproject.task.application.dto;

/**
 * 关联单据新增入参（B-P4-03）
 *
 * @param createTaskId   当前任务ID
 * @param targetTaskId   关联任务ID（targetType=task）
 * @param targetType     目标类型 task/external
 * @param externalNo     外部单据号
 * @param externalType   外部单据类型
 * @param relationType   关联类型 preceding/succeeding/blocking/reference/similar
 * @param remark         备注
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskRelationCreateDTO(
        Long createTaskId,
        Long targetTaskId,
        String targetType,
        String externalNo,
        String externalType,
        String relationType,
        String remark
) {
}
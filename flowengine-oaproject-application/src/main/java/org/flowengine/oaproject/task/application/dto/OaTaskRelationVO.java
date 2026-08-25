package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 关联单据视图（B-P4-03）
 *
 * @param id          关联ID
 * @param taskId      当前任务ID
 * @param targetTaskId 关联任务ID
 * @param targetTitle 关联任务标题（task 类型时）
 * @param targetType  目标类型 task/external
 * @param externalNo  外部单据号
 * @param externalType 外部单据类型
 * @param relationType 关联类型
 * @param remark      备注
 * @param createTime  创建时间
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskRelationVO(
        Long id,
        Long taskId,
        Long targetTaskId,
        String targetTitle,
        String targetType,
        String externalNo,
        String externalType,
        String relationType,
        String remark,
        LocalDateTime createTime
) {
}
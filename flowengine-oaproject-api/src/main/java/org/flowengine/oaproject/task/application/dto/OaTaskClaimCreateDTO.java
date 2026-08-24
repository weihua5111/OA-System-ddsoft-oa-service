package org.flowengine.oaproject.task.application.dto;

import java.util.List;

/**
 * 打开发布抢单池入参（B-P3-03）
 *
 * @param createTaskId  任务ID
 * @param skillTags     任务技能要求（可空）
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskClaimCreateDTO(
        Long createTaskId,
        List<String> skillTags
) {
}
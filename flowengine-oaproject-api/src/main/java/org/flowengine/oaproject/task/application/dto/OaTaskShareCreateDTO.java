package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 创建分享链接入参（B-P3-01）
 *
 * @param createTaskId 被分享任务ID
 * @param permission   权限 view/comment/upload/progress
 * @param password     访问密码（可空）
 * @param expireTime   过期时间（可空=永久）
 * @param watermark    是否加水印 1开/0关
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskShareCreateDTO(
        Long createTaskId,
        String permission,
        String password,
        LocalDateTime expireTime,
        Integer watermark
) {
}
package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 分享链接视图（B-P3-01）
 *
 * @param shareId   分享ID
 * @param taskId    任务ID
 * @param taskTitle 任务标题快照
 * @param token     分享令牌
 * @param permission 权限
 * @param expireTime 过期时间
 * @param watermark  是否加水印
 * @param status     状态 1有效/0已撤销
 * @param viewCount  访问次数
 * @param createBy   创建人
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskShareVO(
        Long shareId,
        Long taskId,
        String taskTitle,
        String token,
        String permission,
        LocalDateTime expireTime,
        Integer watermark,
        Integer status,
        Integer viewCount,
        Long createBy
) {
}
package org.flowengine.oaproject.task.application.dto;

/**
 * 通知创建入参（B-P3-02）
 *
 * @param createUserId 接收人
 * @param createTaskId 关联任务
 * @param title        标题
 * @param content      内容
 * @param channel      渠道 system/im/email/sms
 * @param level        级别 1普通/2强
 * @param bizType      业务类型
 * @param bizId        业务ID
 * @param mergeKey     合并分组键
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskNotifyCreateDTO(
        Long createUserId,
        Long createTaskId,
        String title,
        String content,
        String channel,
        Integer level,
        String bizType,
        Long bizId,
        String mergeKey
) {
}
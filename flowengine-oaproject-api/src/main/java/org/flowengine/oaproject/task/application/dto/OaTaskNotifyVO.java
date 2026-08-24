package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 通知记录视图（B-P3-02）
 *
 * @param id         通知ID
 * @param taskId     关联任务
 * @param title      标题
 * @param content    内容
 * @param channel    渠道
 * @param level      级别 1普通/2强
 * @param bizType    业务类型
 * @param bizId      业务ID
 * @param readFlag   0未读/1已读
 * @param suppressed 是否被免打扰抑制（仅入库不推送）
 * @param readTime   阅读时间
 * @param createTime 创建时间
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskNotifyVO(
        Long id,
        Long taskId,
        String channel,
        String title,
        String content,
        Integer level,
        String bizType,
        Long bizId,
        Integer readFlag,
        boolean suppressed,
        LocalDateTime readTime,
        LocalDateTime createTime
) {
}
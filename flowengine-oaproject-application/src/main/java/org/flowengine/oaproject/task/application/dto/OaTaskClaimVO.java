package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 抢单池条目视图（B-P3-03）
 *
 * @param id          池条目ID
 * @param taskId      任务ID
 * @param taskTitle   任务标题
 * @param claimerId   认领人
 * @param claimerName 认领人姓名
 * @param status      1可认领/0已领取
 * @param claimTime   认领时间
 * @param createTime  发布时间
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskClaimVO(
        Long id,
        Long taskId,
        String taskTitle,
        Long claimerId,
        String claimerName,
        Integer status,
        LocalDateTime claimTime,
        LocalDateTime createTime
) {
}
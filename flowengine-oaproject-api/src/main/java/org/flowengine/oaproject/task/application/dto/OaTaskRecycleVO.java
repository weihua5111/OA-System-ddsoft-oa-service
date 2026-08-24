package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 回收站任务 VO（B-P1-03）
 *
 * @param id         任务ID
 * @param taskNo     流水号
 * @param title      标题
 * @param ownerId    负责人ID
 * @param progress   进度
 * @param status     状态
 * @param statusName 状态名
 * @param projectId  所属项目
 * @param deleteBy   删除人ID
 * @param deleteTime 删除时间
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskRecycleVO(
        Long id,
        String taskNo,
        String title,
        Long ownerId,
        Integer progress,
        Integer status,
        String statusName,
        Long projectId,
        Long deleteBy,
        LocalDateTime deleteTime
) {
}
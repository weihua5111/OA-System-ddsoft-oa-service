package org.flowengine.oaproject.task.application.dto;

import java.time.LocalTime;

/**
 * 通知规则保存入参（B-P3-02）
 *
 * @param ruleId      规则ID（空=新增）
 * @param setUserId   用户ID
 * @param channel     渠道
 * @param dndStart    免打扰窗口起
 * @param dndEnd      免打扰窗口止
 * @param advanceDays 提前N天
 * @param mergeFlag   是否合并 1/0
 * @param enabled     是否启用 1/0
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskNotifyRuleDTO(
        Long ruleId,
        Long setUserId,
        String channel,
        LocalTime dndStart,
        LocalTime dndEnd,
        Integer advanceDays,
        Integer mergeFlag,
        Integer enabled
) {
}
package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 任务验收单 VO（B-P1-01）
 *
 * @param id           验收单ID
 * @param taskId       任务ID
 * @param mode         验收方式
 * @param acceptanceItems 验收项清单
 * @param result       0待验收 1通过 2驳回
 * @param score        质量评分
 * @param comment      评语/原因
 * @param approverId   处理人ID
 * @param approverName 处理人姓名
 * @param passCount    已通过人数
 * @param requiredCount 需通过人数
 * @param approveTime  通过/驳回时间
 * @param statusName   结果名
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskAcceptanceVO(
        Long id,
        Long taskId,
        String mode,
        List<String> acceptanceItems,
        Integer result,
        Integer score,
        String comment,
        Long approverId,
        String approverName,
        Integer passCount,
        Integer requiredCount,
        LocalDateTime approveTime,
        String statusName
) {
}
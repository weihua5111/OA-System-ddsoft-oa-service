package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 任务提交审计 VO（B-P1-02）
 *
 * @param id               审计ID
 * @param taskId           任务ID
 * @param submitNote       提交说明
 * @param deliverableList  交付物清单
 * @param checkResult      校验结果 0待校验 1通过 2未通过
 * @param checkDetail      校验明细
 * @param snapshot         提交时快照(JSON Map)
 * @param auditTrajectory  审批轨迹
 * @param submitterId      提交人ID
 * @param submitterName    提交人姓名
 * @param submitTime       提交时间
 * @param checkResultName  校验结果名
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskAuditVO(
        Long id,
        Long taskId,
        String submitNote,
        List<String> deliverableList,
        Integer checkResult,
        String checkDetail,
        Map<String, Object> snapshot,
        List<String> auditTrajectory,
        Long submitterId,
        String submitterName,
        LocalDateTime submitTime,
        String checkResultName
) {
}
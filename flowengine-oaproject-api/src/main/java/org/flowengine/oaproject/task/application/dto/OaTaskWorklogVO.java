package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 任务工时 VO（B-P1-04）
 *
 * @param id           主键
 * @param taskId       任务ID
 * @param workDate     工时日期
 * @param hours        工时(小时)
 * @param content      工作内容
 * @param status       审批状态 0待审批 1通过 2驳回
 * @param statusName   审批状态名
 * @param abnormalFlag 单日超标准预警 0正常 1异常
 * @param auditUserId  审批人ID
 * @param auditUserName 审批人
 * @param auditComment 审批意见
 * @param auditTime    审批时间
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskWorklogVO(
        Long id,
        Long taskId,
        LocalDate workDate,
        Integer hours,
        String content,
        Integer status,
        String statusName,
        Integer abnormalFlag,
        Long auditUserId,
        String auditUserName,
        String auditComment,
        LocalDateTime auditTime
) {
}
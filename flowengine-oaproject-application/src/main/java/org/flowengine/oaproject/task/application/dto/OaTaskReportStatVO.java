package org.flowengine.oaproject.task.application.dto;

/**
 * 参与人汇报统计（任务详情「汇报」面板头部用）
 *
 * <p>20261023-chenweihua：「是否有汇报记录 / 汇报了多少次 / 是否完成 / 是否超时」
 * 全部由 collab_task_report 按 create_by 聚合 + collab_task 的到期时间推导，
 * 不额外建列，避免冗余字段与真实数据不一致。
 *
 * @param userId         成员 id
 * @param userName       成员姓名
 * @param role           OWNER=负责人 PARTICIPANT=参与人
 * @param reportCount    汇报次数
 * @param reported       是否已有汇报记录
 * @param lastReportTime 最近一次汇报时间 yyyy-MM-dd HH:mm:ss
 * @param finished       最近一次汇报的「是否完成任务」NULL未表态 0未完成 1已完成
 * @param finishProgress 最近一次汇报的完成百分比
 * @param overdue        是否超时（任务已过计划结束/到期日且未完成）
 * @param unreviewedCount 该成员未被负责人评价的汇报条数（结项门槛用）
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskReportStatVO(
        Long userId,
        String userName,
        String role,
        Integer reportCount,
        Boolean reported,
        String lastReportTime,
        Integer finished,
        Integer finishProgress,
        Boolean overdue,
        Integer unreviewedCount
) {
}

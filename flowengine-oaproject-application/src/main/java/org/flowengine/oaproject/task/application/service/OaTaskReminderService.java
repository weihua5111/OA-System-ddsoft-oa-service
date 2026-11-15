package org.flowengine.oaproject.task.application.service;

/**
 * 任务提醒调度服务（P1-01 三档递进提醒 + P1-06 未读回执提醒）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskReminderService {

    /**
     * 扫描未终结任务，按「提前预警 → 到期提醒 → 逾期升级」三档生成通知。
     * 每档每任务每天最多一条（mergeKey 含日期去重），免打扰由通知服务统一抑制。
     *
     * @return 本次实际发送条数
     */
    int scanReminders();

    /**
     * 扫描超过 24h 未读的阅读回执，按用户汇总提醒（每人每天一条）。
     *
     * @return 本次实际发送条数
     */
    int scanUnreadReceipts();
}
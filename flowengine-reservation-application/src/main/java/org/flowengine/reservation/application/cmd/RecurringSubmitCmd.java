package org.flowengine.reservation.application.cmd;

import java.time.LocalDate;
import java.util.List;

/**
 * 周期性预约提交入参。
 * 20261007-chenweihua：P3-5。频率与次数二选一或同时给（同时给时取交集），
 * 由应用层按 endDate 与 repeatCount 中较早到达者停止生成。
 *
 * @param serviceId    服务主键
 * @param slotId       基准时段主键，作为每周/每月生成子单的时间模板
 * @param freq         daily/weekly/monthly
 * @param weekDays     周频率时的星期集合（1=周一 … 7=周日）
 * @param monthDays    月频率时的日期集合
 * @param repeatCount  重复次数，0 表示按 endDate 截止
 * @param startDate    首次日期
 * @param endDate      截止日期，可空
 * @param quantity     每次份数
 * @param applyData    申请表单内容快照
 * @param skipConflict 冲突时是否跳过（缺省 true=能约几期算几期，文档 P3-4；传 false 则整批失败）
 */
public record RecurringSubmitCmd(
    Long serviceId,
    Long slotId,
    String freq,
    List<Integer> weekDays,
    List<Integer> monthDays,
    Integer repeatCount,
    LocalDate startDate,
    LocalDate endDate,
    Integer quantity,
    String applyData,
    Boolean skipConflict
) {
}

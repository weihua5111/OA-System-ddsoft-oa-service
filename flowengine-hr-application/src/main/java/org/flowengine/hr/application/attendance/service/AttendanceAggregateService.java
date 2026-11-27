package org.flowengine.hr.application.attendance.service;

import org.flowengine.hr.domain.attendance.entity.HrAttendanceDaily;

import java.time.LocalDate;

/**
 * 考勤聚合服务（B1-T5，前端 attendance-effects.ts recalcDaily/refreshMonthly 同语义）。
 * 20261117-chenweihua：日汇总是派生投影（打卡+生效单据→judgePunch/leaveHours），upsert by (userId,workDate)
 * 保留行 id；月报以日汇总为唯一输入（aggregateDaily），overtimeHours 从已生效加班单据按 payHours 回填；
 * 已锁定月报拒绝刷新/重算（TC-ATT-09，锁定计数冻结为 P2 薪酬输入）。派生投影不写变更台账（留痕在源头）。
 */
public interface AttendanceAggregateService {

    /**
     * 重算员工某日日汇总（upsert 保留行 id）；员工不存在/无班次返回 null（前端静默跳过同口径）；
     * 该人该月月报已锁定抛业务异常拒绝（前端 recalcDaily 静默跳过，后端按需求说明门禁显式拒绝）。
     */
    HrAttendanceDaily recalcDaily(Long userId, LocalDate date);

    /**
     * 刷新某月全员月报（在职 regular/probation；锁定行跳过；无日汇总且无既有月报不臆造零行），
     * 返回结果文案「已刷新 X 人月报[，跳过锁定 Y 人]」。month 须为 'yyyy-MM'。
     */
    String refreshMonthly(String month);

    /**
     * 加班计薪回填（T2 交接：aggregateDaily.overtimeHours 恒 0 由单据聚合回填）：
     * 重算该人该月已生效加班单据 payHours 合计写回既有月报行；无月报行不臆造（refresh 时创建），锁定行跳过。
     */
    void backfillOvertimeHours(Long userId, String month);
}

package org.flowengine.hr.application.attendance.service;

/**
 * 月报锁定服务（B1-T5，前端 attendance-effects.ts lockMonthly/unlockMonthly 同语义，TC-ATT-10）。
 * 20261117-chenweihua：锁定/解锁幂等短路；locked/lockedBy/lockedTime 三字段成组维护；
 * 锁定后该人该月日汇总重算/月报刷新/单据生效一律拒绝（门禁在聚合/联动服务内把关）。
 * hr:att:lock 权限 Controller 复核。
 *
 * <p>B2 挂点：锁定月报是 P2 薪酬核算的冻结输入（shouldDays/actualDays/leaveHours/overtimeHours
 * 与迟到早退旷工计数），薪酬核算接入时只消费 locked=true 行，解锁重算后须重新核算。
 */
public interface MonthlyLockService {

    /** 锁定月报（已锁定幂等返回），lockedBy=登录账号、lockedTime=当前时刻 */
    void lock(Long id);

    /** 解锁月报（未锁定幂等返回），lockedBy/lockedTime 清空 */
    void unlock(Long id);
}

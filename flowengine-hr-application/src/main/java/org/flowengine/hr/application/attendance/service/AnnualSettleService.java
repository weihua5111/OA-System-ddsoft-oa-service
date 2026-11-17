package org.flowengine.hr.application.attendance.service;

/**
 * 离职年假结算服务（B1-T5，前端 attendance-effects.ts settleAnnualOnLeave + leave-balance.vue saveSettle
 * 同语义，TC-ATT-12）。20261117-chenweihua：settleAnnual 折算最后工作日年度的年假账本，
 * 原子成对写 settle 流水（amount=折算应折薪天数，P2 薪酬消费）+ quota 收敛为 used 关闭账本；
 * 幂等守卫=该账本已有 settle 流水即跳过；在途冻结（frozen>0）跳过由余额页手动结算兜底；
 * 无账本/日期非法返回 0。B0 离职生效事务内调用（OffboardingEffectServiceImpl 接线）。
 */
public interface AnnualSettleService {

    /**
     * 结算员工 lastWorkDate 年度的全部年假账本，返回折算合计天数（round2）。
     * sourceDoc 溯源离职单 id（手动结算兜底路径可空串）。
     */
    double settleAnnualOnLeave(Long userId, String lastWorkDate, String sourceDoc);
}

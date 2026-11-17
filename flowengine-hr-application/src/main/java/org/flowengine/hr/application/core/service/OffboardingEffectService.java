package org.flowengine.hr.application.core.service;

/**
 * 离职生效联动服务（需求 §6.2 / FR-CORE-19，前端 hr-effects.ts effectOffboarding 同语义）。
 * 20261117-chenweihua：交接门禁先于一切写入（任一项未完成整体拒绝）；单事务内停账号
 * （ISysUserService.updateUserStatus）、终止 active/expiring 合同、回写离职单 effected+最后工作日、
 * 逐字段留痕；empStatus 由投影派生 left/retired。幂等：已 effected 直接返回。
 * 年假结算联动（前端 settleAnnualOnLeave）已接线（20261117-chenweihua B1-T5，AnnualSettleService 同事务调用）。
 */
public interface OffboardingEffectService {

    /** 离职生效，幂等 */
    void effect(Long offboardingId);
}

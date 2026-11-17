package org.flowengine.hr.application.core.service;

/**
 * 入职生效联动服务（需求 §6.2 / FR-CORE-11，前端 onboarding-effect.ts 同语义）。
 * 20261117-chenweihua：单事务内创建 sys_user（ISysUserService）+ extension 三列 +
 * 首份劳动合同 + 薪资沿革 + 留痕，回写入职单 effected/工号/user_id；失败整体回滚。
 * 幂等：已 effected 直接返回。审批仅预留（B0 直接生效路径，approved 态手动标记）。
 */
public interface OnboardingEffectService {

    /** 入职生效（建账号/建档/合同/留痕/回写），幂等 */
    void effect(Long onboardingId);
}
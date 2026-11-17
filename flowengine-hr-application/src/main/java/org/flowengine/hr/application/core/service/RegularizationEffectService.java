package org.flowengine.hr.application.core.service;

/**
 * 转正生效联动服务（需求 §6.2，前端 hr-effects.ts effectRegularization 同语义）。
 * 20261117-chenweihua：单事务内回写转正单 effected+转正日期、sys_user.formal_date、
 * 职级（extension.job_level_id）、调薪薪资沿革与逐字段留痕；empStatus 由投影派生自动转 regular。
 * 幂等：已 effected 直接返回；仅试用期员工可转正（R37）。
 */
public interface RegularizationEffectService {

    /** 转正生效，幂等 */
    void effect(Long regularizationId);
}
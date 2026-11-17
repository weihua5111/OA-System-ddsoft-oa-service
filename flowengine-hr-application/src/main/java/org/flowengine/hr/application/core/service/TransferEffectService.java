package org.flowengine.hr.application.core.service;

/**
 * 异动生效联动服务（需求 §6.2，前端 hr-effects.ts effectTransfer 同语义）。
 * 20261117-chenweihua：单事务内更新 sys_user.dept_id / sys_user_post 主岗位 /
 * extension.job_level_id，调薪写薪资沿革；before_data 以生效时点真实快照留痕，逐字段 changeLog。
 * 幂等：已 effected 直接返回。薪资版本（定薪档案）B2 挂点预留。
 */
public interface TransferEffectService {

    /** 异动生效，幂等 */
    void effect(Long transferId);
}
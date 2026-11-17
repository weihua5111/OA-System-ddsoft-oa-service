package org.flowengine.hr.application.core.service;

/**
 * 单据状态标记服务（B0「直接生效」路径的审批手动标记，需求 §6.1 / §9 审批预留）。
 * 20261117-chenweihua：状态机与前端 demo/logic.ts docTransition 完全同口径
 * （draft→submit→pending→approve/reject→approved/rejected；approved→effect 走各生效服务；
 * cancel/resubmit 照 TRANSITIONS 表）。approve/reject 的权限点 hr:core:approve 由 Controller
 * 写入口复核（R31），本服务只做状态机与数据规则。不接 Flowable，process_instance_id 恒空。
 */
public interface HrDocActionService {

    /**
     * 执行状态迁移（submit/approve/reject/cancel/resubmit；effect 不在此入口）。
     * @param docType 单据类型：onboarding / regularization / transfer / offboarding
     * @param id 单据主键
     * @param action 动作
     * @param comment 审批意见（approve/reject 时写入 approval_comment，可空）
     */
    void apply(String docType, Long id, String action, String comment);
}
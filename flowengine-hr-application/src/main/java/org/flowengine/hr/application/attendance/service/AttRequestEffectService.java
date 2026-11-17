package org.flowengine.hr.application.attendance.service;

/**
 * 假勤单据联动服务（B1-T5，前端 attendance-effects.ts freezeLeave/unfreezeLeave/effectAttRequest
 * + request.vue onAction 同语义，服务端单事务原子写余额+流水）。
 * 20261117-chenweihua：裁决红线——通用 CRUD 无副作用留痕（T3 修复后口径），冻结/解冻/扣减/调休入账
 * 全部收敛在本专用服务内部成对写（不经通用 create）；状态门照前端 demo/logic.ts docTransition。
 * submit=hr:att:request，approve/reject/cancel/effect=hr:att:approve（Controller 复核）。
 */
public interface AttRequestEffectService {

    /** 提交送审：draft→pending；请假类先模型重校+deductBalance 校验+冻结（余额不足整体拒绝零写入） */
    void submit(Long id);

    /** 审批通过：pending→approved（服务端写审批人/时间/意见，防伪造） */
    void approve(Long id, String comment);

    /** 驳回：pending→rejected + 解冻（账本净额幂等，跨账本解冻照前端 I1 修复口径） */
    void reject(Long id, String comment);

    /** 撤销：draft/pending/approved/rejected→cancelled + 解冻（净额<=0 短路，重复调用幂等） */
    void cancel(Long id);

    /**
     * 重新提交（20261117-chenweihua B1-T6）：rejected→draft（照 B0 core resubmit 口径，
     * 前端 hr-doc-drawer.vue rejected 态「重新提交」按钮消费）；rejected 在 reject 时已解冻，
     * 此处仅翻状态零余额联动，再冻结由 submit 承载。
     */
    void resubmit(Long id);

    /** 生效：approved→effected 五类原子联动；effected 幂等短路；涉及已锁定月报整体拒绝 */
    void effect(Long id);
}

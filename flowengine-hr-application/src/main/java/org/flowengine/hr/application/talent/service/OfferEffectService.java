package org.flowengine.hr.application.talent.service;

/**
 * Offer 跨域联动服务（B3-T5，FR-REC-05）。
 * 20261117-chenweihua：前端语义真源 D:\dev\oa-web\src\views\hr\demo\talent-effects.ts
 * acceptOffer(L43)/depositOfferTalent(L122) + offer.vue offerAction 状态机的后端单事务承接。
 * 通用 CRUD 无副作用红线：状态流转/入职投影/人才沉淀/留痕只在本专用服务写。
 */
public interface OfferEffectService {

    /**
     * 接受 Offer（offer.vue accept 动作 + talent-effects.acceptOffer 合并承接）：
     * sent→accepted + 生成/同步待入职（幂等键 candidateId，draft 态，生效走 B0 OnboardingEffect）；
     * 过期门：sent 且 expireDate 已过 → 自动转 expired + 人才沉淀（前端 expiredByGate 同口径）；
     * accepted 幂等短路状态流转，仅按 Offer 真源同步入职预填（effected 复用不回改）。
     */
    AcceptResult accept(Long offerId);

    /**
     * 拒绝/过期沉淀人才库（talent-effects.depositOfferTalent）：sent→rejected/expired +
     * 候选人沉淀 hr_talent（tags/来源 candidate）+ 跟进记录 + candidate.talentId 回填；
     * 已是目标态幂等短路零写入；其余状态拒。
     */
    void deposit(Long offerId, String reason);

    /**
     * 状态标记（offer.vue OFFER_TRANSITIONS 非联动段）：submit draft→pending /
     * approve pending→sent / back pending→draft；留痕 entity=offer field=状态。
     * accept/reject/expire 走 accept/deposit 专用方法（带联动），本方法拒绝。
     */
    void mark(Long offerId, String action);

    /** accept 结果：message 展示文案；onboardingId 联动产物（过期自动沉淀路径为 null） */
    record AcceptResult(String message, String onboardingId) {
    }
}
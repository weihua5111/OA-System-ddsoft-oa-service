package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerMessageReadAllCmd;
import org.flowengine.partner.application.cmd.PartnerMessageReadCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMessage;
import org.flowengine.partner.domain.query.FePartnerMessageQuery;

/**
 * 站内信应用服务（契约 05 卷 §5.9 专项族 notify / 附录 A.100.18，真源 demo/notify.ts）。
 *
 * <p>20261116-chenweihua：站内信只追加不修改、已读态只翻转不删除 ⇒ 仅分页读 + 标记已读。
 * 契约无 subscription/expiry 端点（C.17 toggleSubscription/updateAheadDays/subscriptionList/expiryItems 为 demo-only，不实现）。
 * 默认序 read ASC（未读优先）→ createdAt DESC → id ASC；read-all 返回含计数的成功文案。</p>
 */
public interface FePartnerNotifyService {

    /** 站内信分页（category/keyword/onlyUnread 过滤） */
    PageResult<FePartnerMessage> pageMessage(int pageNum, int pageSize, FePartnerMessageQuery query);

    /** 批量标记已读：null/空 ids 静默 no-op，只翻转未读行 */
    void markRead(PartnerMessageReadCmd cmd);

    /** 全部标记已读：返回「已标记 {count} 条消息为已读」；partnerId 非空仅该伙伴未读，null 全局所有未读 */
    String markAllRead(PartnerMessageReadAllCmd cmd);
}

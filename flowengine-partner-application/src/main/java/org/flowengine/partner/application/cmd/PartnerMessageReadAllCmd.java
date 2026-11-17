package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 站内信全部标记已读入参（契约 05 卷 §5.9 POST /partner/notify/message/read-all，真源 demo/notify.ts markAllRead）。
 * 20261116-chenweihua：partnerId 非空时仅该伙伴的未读（不含 partner_id 为 null 的全局公告）；null 时全局所有未读。
 */
@Data
@Accessors(chain = true)
public class PartnerMessageReadAllCmd {

    /** 伙伴主档 id（可空：空＝全局所有未读） */
    private Long partnerId;
}

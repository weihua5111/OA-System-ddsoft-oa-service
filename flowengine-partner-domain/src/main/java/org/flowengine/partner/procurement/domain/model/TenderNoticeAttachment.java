package org.flowengine.partner.procurement.domain.model;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 公告附件（附录 NoticeAttachment，fe_tender_notice.attachments JSON 元素）。
 * 20261117-chenweihua：name/size（size 为带单位文案，如 "1.2 MB"）。
 */
@Data
@Accessors(chain = true)
public class TenderNoticeAttachment {
    private String name;
    private String size;
}
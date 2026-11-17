package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 发布公告入参（契约 06 卷 §6.5.2 POST /partner/procurement/notice/publish）。
 * 20261117-chenweihua：noticeId 待发布公告主键；null 守卫由服务层给出。
 */
@Data
@Accessors(chain = true)
public class TenderNoticePublishCmd {
    private Long noticeId;
}
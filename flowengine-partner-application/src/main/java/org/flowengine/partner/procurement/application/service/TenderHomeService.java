package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.procurement.application.cmd.FeedbackInput;
import org.flowengine.partner.procurement.application.view.FeedbackRecord;
import org.flowengine.partner.procurement.application.view.PortalContact;
import org.flowengine.partner.procurement.application.view.PortalDocument;
import org.flowengine.partner.procurement.application.view.PortalHelpItem;
import org.flowengine.partner.procurement.application.view.PortalNewsItem;
import org.flowengine.partner.procurement.application.view.PortalStats;

import java.util.List;

/**
 * 采购门户首页内容与投诉建议（契约 06 §6.8）。
 *
 * <p>资讯/制度/帮助/联系/平台统计只读；投诉建议提交走标题 4–50 字、内容 10–500 字校验，
 * 成功落受理队列（status=accepted）并返回雪花受理编号。</p>
 */
public interface TenderHomeService {

    List<PortalNewsItem> news();

    List<PortalDocument> documents();

    List<PortalHelpItem> help();

    PortalContact contact();

    PortalStats stats();

    List<FeedbackRecord> feedbackList();

    /** 提交投诉建议，返回受理编号（雪花 id 字符串）。 */
    String submitFeedback(FeedbackInput input);
}

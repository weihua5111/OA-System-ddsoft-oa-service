package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderNoticePublishCmd;
import org.flowengine.partner.procurement.domain.entity.FeTenderNotice;
import org.flowengine.partner.procurement.domain.query.FeTenderNoticeQuery;

import java.util.List;

/**
 * 招标公告应用服务（契约 06 卷 §6.5.1 读 + §6.5.2 发布 + §6.5.3 主档 CRUD）。
 * 20261117-chenweihua：仅草稿可发布；candidate 类发布后公示截止 now+3 日。
 */
public interface FeTenderNoticeService {

    PageResult<FeTenderNotice> pageNotice(int pageNum, int pageSize, FeTenderNoticeQuery query);

    Long createNotice(FeTenderNotice entity);

    void updateNotice(FeTenderNotice entity);

    void deleteNotice(List<Long> ids);

    FeTenderNotice publish(TenderNoticePublishCmd cmd);
}
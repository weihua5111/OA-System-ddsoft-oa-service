package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.view.AwardPublicInfo;
import org.flowengine.partner.procurement.application.view.LotPublicInfo;
import org.flowengine.partner.procurement.application.view.ProjectPublicInfo;
import org.flowengine.partner.procurement.application.view.PublicNotice;
import org.flowengine.partner.procurement.application.view.PublicResult;
import org.flowengine.partner.procurement.domain.query.PublicNoticeFilter;

/**
 * 对外公开门户只读服务（契约 06 卷 §6.6 公开信息，无需登录）。
 * 20261117-chenweihua：服务端裁剪——公告只返回 published 且公开范围；预算只给 budgetHint；
 * 结果公示不含内部废标原因，objectionCount 只给数量。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
public interface TenderPortalPublicService {

    PageResult<PublicNotice> pageNotices(int pageNum, int pageSize, PublicNoticeFilter filter);

    PublicNotice noticeDetail(Long id);

    PageResult<PublicNotice> projectNotices(int pageNum, int pageSize, Long projectId);

    PageResult<PublicResult> pageResults(int pageNum, int pageSize);

    LotPublicInfo lotInfo(Long lotId);

    ProjectPublicInfo projectInfo(Long projectId);

    AwardPublicInfo awardInfo(Long lotId);
}
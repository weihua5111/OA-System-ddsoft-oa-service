package org.flowengine.partner.procurement.api.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.procurement.application.service.TenderPortalPublicService;
import org.flowengine.partner.procurement.application.view.AwardPublicInfo;
import org.flowengine.partner.procurement.application.view.LotPublicInfo;
import org.flowengine.partner.procurement.application.view.ProjectPublicInfo;
import org.flowengine.partner.procurement.application.view.PublicNotice;
import org.flowengine.partner.procurement.application.view.PublicResult;
import org.flowengine.partner.procurement.domain.query.PublicNoticeFilter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 对外公开门户接口（契约 06 卷 §6.6 公开信息，无需登录）。
 * 服务端裁剪投影，不含预算/限价/他人报价/专家身份；list 顶层 rows。
 *
 */
@Slf4j
@RestController("tenderPortalPublicController")
@RequestMapping("/partner/procurement/public")
@RequiredArgsConstructor
@SaCheckLogin
public class TenderPortalPublicController {

    private final TenderPortalPublicService portalPublicService;

    @GetMapping("/notice/list")
    public TableDataInfo<PublicNotice> noticeList(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  PublicNoticeFilter filter) {
        PageResult<PublicNotice> result = portalPublicService.pageNotices(pageNum, pageSize, filter);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @GetMapping("/notice/{id}")
    public R<PublicNotice> noticeDetail(@PathVariable String id) {
        return R.ok(portalPublicService.noticeDetail(PartnerIds.parse(id)));
    }

    @GetMapping("/project/{projectId}/notices")
    public TableDataInfo<PublicNotice> projectNotices(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      @PathVariable String projectId) {
        PageResult<PublicNotice> result = portalPublicService.projectNotices(pageNum, pageSize, PartnerIds.parse(projectId));
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @GetMapping("/result/list")
    public TableDataInfo<PublicResult> resultList(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize) {
        PageResult<PublicResult> result = portalPublicService.pageResults(pageNum, pageSize);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @GetMapping("/lot/{lotId}")
    public R<LotPublicInfo> lot(@PathVariable String lotId) {
        return R.ok(portalPublicService.lotInfo(PartnerIds.parse(lotId)));
    }

    @GetMapping("/project/{projectId}")
    public R<ProjectPublicInfo> project(@PathVariable String projectId) {
        return R.ok(portalPublicService.projectInfo(PartnerIds.parse(projectId)));
    }

    @GetMapping("/award/{lotId}")
    public R<AwardPublicInfo> award(@PathVariable String lotId) {
        return R.ok(portalPublicService.awardInfo(PartnerIds.parse(lotId)));
    }
}
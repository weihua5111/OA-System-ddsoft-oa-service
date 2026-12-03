package org.flowengine.partner.procurement.api.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.procurement.application.cmd.FeedbackInput;
import org.flowengine.partner.procurement.application.service.TenderCockpitService;
import org.flowengine.partner.procurement.application.service.TenderHomeService;
import org.flowengine.partner.procurement.application.view.FeedbackRecord;
import org.flowengine.partner.procurement.application.view.LabelValue;
import org.flowengine.partner.procurement.application.view.PortalContact;
import org.flowengine.partner.procurement.application.view.PortalDocument;
import org.flowengine.partner.procurement.application.view.PortalHelpItem;
import org.flowengine.partner.procurement.application.view.PortalNewsItem;
import org.flowengine.partner.procurement.application.view.PortalStats;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 采购门户首页内容与投诉建议（契约 06 卷 §6.8，对外公开，无需登录）。
 * 资讯/制度/帮助/反馈列表顶层 rows；联系/统计/分类分布 R 内联；投诉成功返回受理编号。
 *
 */
@Slf4j
@RestController("tenderHomeController")
@RequestMapping("/partner/procurement")
@RequiredArgsConstructor
@SaCheckLogin
public class TenderHomeController {

    private final TenderHomeService homeService;
    private final TenderCockpitService cockpitService;

    @GetMapping("/home/news")
    public TableDataInfo<PortalNewsItem> news() {
        List<PortalNewsItem> rows = homeService.news();
        return new TableDataInfo<>(rows, rows.size());
    }

    @GetMapping("/home/documents")
    public TableDataInfo<PortalDocument> documents() {
        List<PortalDocument> rows = homeService.documents();
        return new TableDataInfo<>(rows, rows.size());
    }

    @GetMapping("/home/help")
    public TableDataInfo<PortalHelpItem> help() {
        List<PortalHelpItem> rows = homeService.help();
        return new TableDataInfo<>(rows, rows.size());
    }

    @GetMapping("/home/contact")
    public R<PortalContact> contact() {
        return R.ok(homeService.contact());
    }

    @GetMapping("/home/stats")
    public R<PortalStats> stats() {
        return R.ok(homeService.stats());
    }

    @GetMapping("/home/category-distribution")
    public R<List<LabelValue>> categoryDistribution() {
        return R.ok(cockpitService.categoryDistribution());
    }

    @GetMapping("/feedback/list")
    public TableDataInfo<FeedbackRecord> feedbackList() {
        List<FeedbackRecord> rows = homeService.feedbackList();
        return new TableDataInfo<>(rows, rows.size());
    }

    @PostMapping("/feedback")
    public R<String> submitFeedback(@RequestBody(required = false) FeedbackInput input) {
        String id = homeService.submitFeedback(input);
        return R.okMsg("已受理，受理编号 " + id + "，处理进展将在本页展示", id);
    }
}

package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.procurement.application.service.TenderPortalExpertService;
import org.flowengine.partner.procurement.application.view.BidOption;
import org.flowengine.partner.procurement.application.view.EvalOverview;
import org.flowengine.partner.procurement.application.view.ExpertAssignment;
import org.flowengine.partner.procurement.application.view.PendingTodo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 专家/评委工作台接口（契约 06 卷 §6.6，token 身份 = expert/judge）。
 * 20261117-chenweihua：expertId 由认证门户会话传入，服务端按委员会身份过滤；
 * 投标人选项匿名编号（P9），不暴露供应商名；list 顶层 rows。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Slf4j
@RestController("tenderPortalExpertController")
@RequestMapping("/partner/procurement/expert")
@RequiredArgsConstructor
@SaCheckLogin
public class TenderPortalExpertController {

    private final TenderPortalExpertService portalExpertService;

    @GetMapping("/assignments")
    public TableDataInfo<ExpertAssignment> assignments(@RequestParam(defaultValue = "1") int pageNum,
                                                       @RequestParam(defaultValue = "10") int pageSize,
                                                       @RequestParam Long expertId) {
        PageResult<ExpertAssignment> result = portalExpertService.assignments(pageNum, pageSize, expertId);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @GetMapping("/todos")
    public TableDataInfo<PendingTodo> todos(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            @RequestParam Long expertId) {
        PageResult<PendingTodo> result = portalExpertService.todos(pageNum, pageSize, expertId);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @GetMapping("/evaluation/{evaluationId}/overview")
    public R<EvalOverview> overview(@PathVariable String evaluationId, @RequestParam Long expertId) {
        return R.ok(portalExpertService.overview(PartnerIds.parse(evaluationId), expertId));
    }

    @GetMapping("/evaluation/{evaluationId}/bid-options")
    public R<List<BidOption>> bidOptions(@PathVariable String evaluationId, @RequestParam Long expertId) {
        return R.ok(portalExpertService.bidOptions(PartnerIds.parse(evaluationId), expertId));
    }
}
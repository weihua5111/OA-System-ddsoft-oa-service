package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerServiceTicketCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketLinkKnowledgeCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketRateCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketReopenCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketResolveCmd;
import org.flowengine.partner.application.cmd.PartnerServiceTicketRespondCmd;
import org.flowengine.partner.application.service.FePartnerServiceTicketService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerServiceTicket;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 服务工单接口（契约 05 卷 §5.4：/partner/service/ticket，穷尽 10 端点）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * 权限复用桥接 ticket 资源段：list → partner:ticket:list；create → partner:ticket:add；
 * 八个动作 → partner:ticket:edit（与 scorecard 复用 performance 段同口径，§5.13）。
 * create 回新 id（R.ok("操作成功", id)）；动作端点回成功文案（R.okMsg）。
 * id 路径按 String 接收经 PartnerIds 转 Long；带 body 的动作端点把路径 id 回填进 cmd，
 * 无 body 的动作（feedback/resume/close）直接传 Long id。</p>
 */
@Slf4j
@RestController("partnerServiceTicketController")
@RequestMapping("/partner/service/ticket")
@RequiredArgsConstructor
public class FePartnerServiceTicketController {

    private final FePartnerServiceTicketService ticketService;

    @SaCheckPermission("partner:ticket:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerServiceTicket> list(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize) {
        PageResult<FePartnerServiceTicket> result = ticketService.page(pageNum, pageSize);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:ticket:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerServiceTicketCmd cmd) {
        return R.ok("操作成功", String.valueOf(ticketService.create(cmd)));
    }

    @SaCheckPermission("partner:ticket:edit")
    @PostMapping("/{id}/respond")
    public R<Void> respond(@PathVariable String id, @RequestBody PartnerServiceTicketRespondCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        return R.okMsg(ticketService.respond(cmd));
    }

    @SaCheckPermission("partner:ticket:edit")
    @PostMapping("/{id}/feedback")
    public R<Void> feedback(@PathVariable String id) {
        return R.okMsg(ticketService.feedback(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:ticket:edit")
    @PostMapping("/{id}/resume")
    public R<Void> resume(@PathVariable String id) {
        return R.okMsg(ticketService.resume(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:ticket:edit")
    @PostMapping("/{id}/resolve")
    public R<Void> resolve(@PathVariable String id, @RequestBody PartnerServiceTicketResolveCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        return R.okMsg(ticketService.resolve(cmd));
    }

    @SaCheckPermission("partner:ticket:edit")
    @PostMapping("/{id}/close")
    public R<Void> close(@PathVariable String id) {
        return R.okMsg(ticketService.close(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:ticket:edit")
    @PostMapping("/{id}/reopen")
    public R<Void> reopen(@PathVariable String id, @RequestBody PartnerServiceTicketReopenCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        return R.okMsg(ticketService.reopen(cmd));
    }

    @SaCheckPermission("partner:ticket:edit")
    @PostMapping("/{id}/rate")
    public R<Void> rate(@PathVariable String id, @RequestBody PartnerServiceTicketRateCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        return R.okMsg(ticketService.rate(cmd));
    }

    @SaCheckPermission("partner:ticket:edit")
    @PostMapping("/{id}/link-knowledge")
    public R<Void> linkKnowledge(@PathVariable String id, @RequestBody PartnerServiceTicketLinkKnowledgeCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        return R.okMsg(ticketService.linkKnowledge(cmd));
    }
}
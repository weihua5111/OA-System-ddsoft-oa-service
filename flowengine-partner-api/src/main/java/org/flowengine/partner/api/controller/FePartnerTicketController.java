package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerTicketCmd;
import org.flowengine.partner.application.service.FePartnerTicketService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerTicket;
import org.flowengine.partner.domain.query.FePartnerTicketQuery;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 工单快照通用资源接口（契约 05 卷 §5.1 桥接 ticket / 附录 A.29：/partner/ticket）。
 *
 * <p>20261116-chenweihua：owner 档——列表经 PartnerDataScopeResolver 收敛（mine/dept/all），
 * 单条操作经 PartnerDocScopeGuard 守卫。list 直接返回 TableDataInfo（顶层 rows）。
 * 与专项 SLA 工单 /partner/service/ticket 是两套形状，不复用。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerTicketController")
@RequestMapping("/partner/ticket")
@RequiredArgsConstructor
public class FePartnerTicketController {

    private final FePartnerTicketService ticketService;

    @SaCheckPermission("partner:ticket:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerTicket> list(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               FePartnerTicketQuery query) {
        PageResult<FePartnerTicket> result = ticketService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:ticket:query")
    @GetMapping("/{id}")
    public R<FePartnerTicket> detail(@PathVariable String id) {
        return R.ok(ticketService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:ticket:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerTicketCmd cmd) {
        return R.ok("操作成功", String.valueOf(ticketService.create(cmd)));
    }

    @SaCheckPermission("partner:ticket:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerTicketCmd cmd) {
        ticketService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:ticket:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        ticketService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
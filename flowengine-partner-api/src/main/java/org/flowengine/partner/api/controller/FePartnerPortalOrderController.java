package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerPortalOrderCancelCmd;
import org.flowengine.partner.application.cmd.PartnerPortalOrderCmd;
import org.flowengine.partner.application.cmd.PartnerPortalOrderShipCmd;
import org.flowengine.partner.application.service.FePartnerPortalOrderService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerPortalOrder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 伙伴订单接口（契约 05 卷 §5.6：/partner/portal/order，list/create/submit/cancel/confirm-receive）。
 *
 * <p>：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows），
 * partnerId 非空时按门户伙伴身份裁剪。create 回新 id（R.ok("操作成功", id)）；动作回成功文案（R.okMsg）。
 * confirm/ship 是平台侧动作（补齐 submitted→confirmed→shipped 状态链），
 * 与门户自助共用 partner:portal:edit —— 门户鉴权目前粗粒度（partnerId 前端传参、无会话归属校验），
 * 权限隔离待门户独立登录落地后再收紧。
 * 权限段 partner:portal:list/add/edit（门户域统一段，菜单迁移随收尾批补）。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 */
@Slf4j
@RestController("partnerPortalOrderController")
@RequestMapping("/partner/portal/order")
@RequiredArgsConstructor
public class FePartnerPortalOrderController {

    private final FePartnerPortalOrderService orderService;

    @SaCheckPermission("partner:portal:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerPortalOrder> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    @RequestParam(required = false) Long partnerId) {
        PageResult<FePartnerPortalOrder> result = orderService.page(pageNum, pageSize, partnerId);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:portal:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerPortalOrderCmd cmd) {
        return R.ok("操作成功", String.valueOf(orderService.create(cmd)));
    }

    @SaCheckPermission("partner:portal:edit")
    @PostMapping("/{id}/submit")
    public R<Void> submit(@PathVariable String id) {
        return R.okMsg(orderService.submit(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:portal:edit")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable String id, @RequestBody(required = false) PartnerPortalOrderCancelCmd cmd) {
        String reason = cmd == null ? null : cmd.getReason();
        return R.okMsg(orderService.cancel(PartnerIds.parse(id), reason));
    }

    @SaCheckPermission("partner:portal:edit")
    @PostMapping("/{id}/confirm-receive")
    public R<Void> confirmReceive(@PathVariable String id) {
        return R.okMsg(orderService.confirmReceive(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:portal:edit")
    @PostMapping("/{id}/confirm")
    public R<Void> confirm(@PathVariable String id) {
        return R.okMsg(orderService.confirm(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:portal:edit")
    @PostMapping("/{id}/ship")
    public R<Void> ship(@PathVariable String id, @RequestBody PartnerPortalOrderShipCmd cmd) {
        return R.okMsg(orderService.ship(PartnerIds.parse(id), cmd == null ? null : cmd.getTrackingNo()));
    }
}
package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerPortalAfterSalesCmd;
import org.flowengine.partner.application.cmd.PartnerPortalAfterSalesHandleCmd;
import org.flowengine.partner.application.service.FePartnerPortalAfterSalesService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerPortalAfterSales;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 门户售后接口（/partner/portal/afterSales，list/create/cancel/handle）。
 *
 * <p>Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows），
 * partnerId 非空时按门户伙伴身份裁剪。create 回新 id（R.ok("操作成功", id)）；动作回成功文案（R.okMsg）。
 * 权限段沿用门户域统一段 partner:portal:list/add/edit（新增权限点需同步 sys_menu，菜单迁移随收尾批补）。
 * id 路径按 String 接收经 PartnerIds 转 Long。
 *
 * <p>handle 是平台侧动作，与门户自助共用 partner:portal:edit —— 门户鉴权目前是粗粒度
 * （partnerId 由前端传参、无会话归属校验），权限隔离待门户独立登录落地后再收紧。
 */
@Slf4j
@RestController("partnerPortalAfterSalesController")
@RequestMapping("/partner/portal/afterSales")
@RequiredArgsConstructor
public class FePartnerPortalAfterSalesController {

    private final FePartnerPortalAfterSalesService afterSalesService;

    @SaCheckPermission("partner:portal:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerPortalAfterSales> list(@RequestParam(defaultValue = "1") int pageNum,
                                                        @RequestParam(defaultValue = "10") int pageSize,
                                                        @RequestParam(required = false) Long partnerId) {
        PageResult<FePartnerPortalAfterSales> result = afterSalesService.page(pageNum, pageSize, partnerId);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:portal:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerPortalAfterSalesCmd cmd) {
        return R.ok("操作成功", String.valueOf(afterSalesService.create(cmd)));
    }

    @SaCheckPermission("partner:portal:edit")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable String id) {
        return R.okMsg(afterSalesService.cancel(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:portal:edit")
    @PostMapping("/{id}/handle")
    public R<Void> handle(@PathVariable String id, @RequestBody PartnerPortalAfterSalesHandleCmd cmd) {
        return R.okMsg(afterSalesService.handle(PartnerIds.parse(id), cmd));
    }
}

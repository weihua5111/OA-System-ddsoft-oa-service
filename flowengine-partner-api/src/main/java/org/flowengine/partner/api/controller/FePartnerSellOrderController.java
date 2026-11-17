package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerSellOrderCmd;
import org.flowengine.partner.application.service.FePartnerSellOrderService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerSellOrder;
import org.flowengine.partner.domain.query.FePartnerSellOrderQuery;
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
 * 销售订单通用资源接口（契约 03 卷通用资源 sellOrder / 附录 A.39：/partner/sellOrder）。
 *
 * <p>20261116-chenweihua：桥接简化形状，通用 CRUD；与专项渠道订单（authorization/order）是两个资源。
 * 接口形状统一 GET list / GET {id} / POST / PUT / DELETE；list 直接返回 TableDataInfo（顶层 rows）。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerSellOrderController")
@RequestMapping("/partner/sellOrder")
@RequiredArgsConstructor
public class FePartnerSellOrderController {

    private final FePartnerSellOrderService sellOrderService;

    @SaCheckPermission("partner:sell-order:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerSellOrder> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  FePartnerSellOrderQuery query) {
        PageResult<FePartnerSellOrder> result = sellOrderService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:sell-order:query")
    @GetMapping("/{id}")
    public R<FePartnerSellOrder> detail(@PathVariable String id) {
        return R.ok(sellOrderService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:sell-order:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerSellOrderCmd cmd) {
        return R.ok("操作成功", String.valueOf(sellOrderService.create(cmd)));
    }

    @SaCheckPermission("partner:sell-order:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerSellOrderCmd cmd) {
        sellOrderService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:sell-order:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        sellOrderService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}

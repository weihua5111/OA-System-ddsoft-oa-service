package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerOrderCmd;
import org.flowengine.partner.application.dto.PartnerPurchaseOrderBriefDTO;
import org.flowengine.partner.application.service.FePartnerFulfillmentService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerPurchaseOrder;
import org.flowengine.partner.domain.query.FePartnerPurchaseOrderQuery;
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
 * 采购订单通用桥接接口（契约 02 卷 §2.1 + 附录 A.21：/partner/purchaseOrder 简化形）。
 *
 * <p>与专项 /partner/fulfillment/order 共用 fe_partner_purchase_order 表与应用服务，
 * 列表返回简化投影（supplier 名称 + 状态映射 + 行数计数），详情返回完整形。
 * 通用资源页（srm/portal/cockpit）与履约专项页各取所需，避免重复建表。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerPurchaseOrderController")
@RequestMapping("/partner/purchaseOrder")
@RequiredArgsConstructor
public class FePartnerPurchaseOrderController {

    private final FePartnerFulfillmentService fulfillmentService;

    @SaCheckPermission("partner:purchaseOrder:list")
    @GetMapping("/list")
    public TableDataInfo<PartnerPurchaseOrderBriefDTO> list(@RequestParam(defaultValue = "1") int pageNum,
                                                            @RequestParam(defaultValue = "10") int pageSize,
                                                            FePartnerPurchaseOrderQuery query) {
        PageResult<PartnerPurchaseOrderBriefDTO> result = fulfillmentService.pageOrderBrief(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:purchaseOrder:query")
    @GetMapping("/{id}")
    public R<FePartnerPurchaseOrder> detail(@PathVariable String id) {
        return R.ok(fulfillmentService.detailOrder(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:purchaseOrder:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerOrderCmd cmd) {
        return R.ok("操作成功", String.valueOf(fulfillmentService.createOrder(cmd)));
    }

    @SaCheckPermission("partner:purchaseOrder:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerOrderCmd cmd) {
        fulfillmentService.updateOrder(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:purchaseOrder:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        fulfillmentService.removeOrder(PartnerIds.parseList(ids));
        return R.ok();
    }
}
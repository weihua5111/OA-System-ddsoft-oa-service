package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerAsnCmd;
import org.flowengine.partner.application.cmd.PartnerAsnReceiveCmd;
import org.flowengine.partner.application.cmd.PartnerMilestoneCmd;
import org.flowengine.partner.application.cmd.PartnerOrderChangeCmd;
import org.flowengine.partner.application.cmd.PartnerOrderChangeReviewCmd;
import org.flowengine.partner.application.cmd.PartnerOrderCmd;
import org.flowengine.partner.application.cmd.PartnerOrderConfirmCmd;
import org.flowengine.partner.application.cmd.PartnerQcCmd;
import org.flowengine.partner.application.service.FePartnerFulfillmentService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerAsn;
import org.flowengine.partner.domain.entity.FePartnerDeliveryMilestone;
import org.flowengine.partner.domain.entity.FePartnerOrderChange;
import org.flowengine.partner.domain.entity.FePartnerPurchaseOrder;
import org.flowengine.partner.domain.entity.FePartnerQualityCheck;
import org.flowengine.partner.domain.query.FePartnerAsnQuery;
import org.flowengine.partner.domain.query.FePartnerDeliveryMilestoneQuery;
import org.flowengine.partner.domain.query.FePartnerOrderChangeQuery;
import org.flowengine.partner.domain.query.FePartnerPurchaseOrderQuery;
import org.flowengine.partner.domain.query.FePartnerQualityCheckQuery;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 履约域专项接口（契约 02 卷 §2.3：/partner/fulfillment）。
 *
 * <p>Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * 订单 CRUD + 确认/里程碑，ASN CRUD + 收货，质检登记/CRUD，变更申请/审批。
 * 质检与变更审批的成功文案由服务给出（拒收/让步留痕/已登记、变更回写），用 R.okMsg 原样回前端。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerFulfillmentController")
@RequestMapping("/partner/fulfillment")
@RequiredArgsConstructor
public class FePartnerFulfillmentController {

    private final FePartnerFulfillmentService fulfillmentService;

    // ==================== 采购订单 ====================

    @SaCheckPermission("partner:fulfillment:list")
    @GetMapping("/order/list")
    public TableDataInfo<FePartnerPurchaseOrder> orderList(@RequestParam(defaultValue = "1") int pageNum,
                                                           @RequestParam(defaultValue = "10") int pageSize,
                                                           FePartnerPurchaseOrderQuery query) {
        PageResult<FePartnerPurchaseOrder> result = fulfillmentService.pageOrder(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:fulfillment:query")
    @GetMapping("/order/{id}")
    public R<FePartnerPurchaseOrder> orderDetail(@PathVariable String id) {
        return R.ok(fulfillmentService.detailOrder(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:fulfillment:add")
    @PostMapping("/order")
    public R<String> createOrder(@RequestBody PartnerOrderCmd cmd) {
        return R.ok("操作成功", String.valueOf(fulfillmentService.createOrder(cmd)));
    }

    @SaCheckPermission("partner:fulfillment:edit")
    @PutMapping("/order")
    public R<Void> updateOrder(@RequestBody PartnerOrderCmd cmd) {
        fulfillmentService.updateOrder(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:fulfillment:remove")
    @DeleteMapping("/order/{ids}")
    public R<Void> removeOrder(@PathVariable String ids) {
        fulfillmentService.removeOrder(PartnerIds.parseList(ids));
        return R.ok();
    }

    @SaCheckPermission("partner:fulfillment:edit")
    @PostMapping("/order/confirm")
    public R<Void> confirmOrder(@RequestBody PartnerOrderConfirmCmd cmd) {
        fulfillmentService.confirmOrder(cmd);
        return R.ok();
    }

    // ==================== 交付里程碑 ====================

    @SaCheckPermission("partner:fulfillment:list")
    @GetMapping("/order/milestone/list")
    public TableDataInfo<FePartnerDeliveryMilestone> milestoneList(@RequestParam(defaultValue = "1") int pageNum,
                                                                   @RequestParam(defaultValue = "10") int pageSize,
                                                                   FePartnerDeliveryMilestoneQuery query) {
        PageResult<FePartnerDeliveryMilestone> result = fulfillmentService.pageMilestone(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:fulfillment:query")
    @GetMapping("/order/{poId}/milestones")
    public R<List<FePartnerDeliveryMilestone>> milestonesByOrder(@PathVariable String poId) {
        return R.ok(fulfillmentService.milestonesByOrder(PartnerIds.parse(poId)));
    }

    @SaCheckPermission("partner:fulfillment:add")
    @PostMapping("/order/milestone")
    public R<String> addMilestone(@RequestBody PartnerMilestoneCmd cmd) {
        return R.ok("操作成功", String.valueOf(fulfillmentService.addMilestone(cmd)));
    }

    // ==================== ASN 发货 ====================

    @SaCheckPermission("partner:fulfillment:list")
    @GetMapping("/asn/list")
    public TableDataInfo<FePartnerAsn> asnList(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               FePartnerAsnQuery query) {
        PageResult<FePartnerAsn> result = fulfillmentService.pageAsn(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:fulfillment:query")
    @GetMapping("/asn/{id}")
    public R<FePartnerAsn> asnDetail(@PathVariable String id) {
        return R.ok(fulfillmentService.detailAsn(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:fulfillment:query")
    @GetMapping("/order/{poId}/asns")
    public R<List<FePartnerAsn>> asnsByOrder(@PathVariable String poId) {
        return R.ok(fulfillmentService.asnsByOrder(PartnerIds.parse(poId)));
    }

    @SaCheckPermission("partner:fulfillment:add")
    @PostMapping("/asn")
    public R<String> createAsn(@RequestBody PartnerAsnCmd cmd) {
        return R.ok("操作成功", String.valueOf(fulfillmentService.createAsn(cmd)));
    }

    @SaCheckPermission("partner:fulfillment:edit")
    @PutMapping("/asn")
    public R<Void> updateAsn(@RequestBody PartnerAsnCmd cmd) {
        fulfillmentService.updateAsn(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:fulfillment:remove")
    @DeleteMapping("/asn/{ids}")
    public R<Void> removeAsn(@PathVariable String ids) {
        fulfillmentService.removeAsn(PartnerIds.parseList(ids));
        return R.ok();
    }

    @SaCheckPermission("partner:fulfillment:edit")
    @PostMapping("/asn/receive")
    public R<Void> receiveAsn(@RequestBody PartnerAsnReceiveCmd cmd) {
        fulfillmentService.receiveAsn(cmd);
        return R.ok();
    }

    // ==================== 质检 ====================

    @SaCheckPermission("partner:fulfillment:list")
    @GetMapping("/quality-check/list")
    public TableDataInfo<FePartnerQualityCheck> qcList(@RequestParam(defaultValue = "1") int pageNum,
                                                       @RequestParam(defaultValue = "10") int pageSize,
                                                       FePartnerQualityCheckQuery query) {
        PageResult<FePartnerQualityCheck> result = fulfillmentService.pageQc(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:fulfillment:query")
    @GetMapping("/quality-check/{id}")
    public R<FePartnerQualityCheck> qcDetail(@PathVariable String id) {
        return R.ok(fulfillmentService.detailQc(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:fulfillment:query")
    @GetMapping("/order/{poId}/quality-checks")
    public R<List<FePartnerQualityCheck>> checksByOrder(@PathVariable String poId) {
        return R.ok(fulfillmentService.checksByOrder(PartnerIds.parse(poId)));
    }

    @SaCheckPermission("partner:fulfillment:add")
    @PostMapping("/quality-check")
    public R<Void> finishQc(@RequestBody PartnerQcCmd cmd) {
        return R.okMsg(fulfillmentService.finishQc(cmd));
    }

    @SaCheckPermission("partner:fulfillment:edit")
    @PutMapping("/quality-check")
    public R<Void> updateQc(@RequestBody PartnerQcCmd cmd) {
        fulfillmentService.updateQc(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:fulfillment:remove")
    @DeleteMapping("/quality-check/{ids}")
    public R<Void> removeQc(@PathVariable String ids) {
        fulfillmentService.removeQc(PartnerIds.parseList(ids));
        return R.ok();
    }

    // ==================== 订单变更 ====================

    @SaCheckPermission("partner:fulfillment:list")
    @GetMapping("/order/change/list")
    public TableDataInfo<FePartnerOrderChange> changeList(@RequestParam(defaultValue = "1") int pageNum,
                                                          @RequestParam(defaultValue = "10") int pageSize,
                                                          FePartnerOrderChangeQuery query) {
        PageResult<FePartnerOrderChange> result = fulfillmentService.pageChange(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:fulfillment:query")
    @GetMapping("/order/{poId}/changes")
    public R<List<FePartnerOrderChange>> changesByOrder(@PathVariable String poId) {
        return R.ok(fulfillmentService.changesByOrder(PartnerIds.parse(poId)));
    }

    @SaCheckPermission("partner:fulfillment:add")
    @PostMapping("/order/change")
    public R<String> applyChange(@RequestBody PartnerOrderChangeCmd cmd) {
        return R.ok("操作成功", String.valueOf(fulfillmentService.applyChange(cmd)));
    }

    @SaCheckPermission("partner:fulfillment:edit")
    @PostMapping("/order/change/review")
    public R<Void> reviewChange(@RequestBody PartnerOrderChangeReviewCmd cmd) {
        return R.okMsg(fulfillmentService.reviewChange(cmd));
    }
}
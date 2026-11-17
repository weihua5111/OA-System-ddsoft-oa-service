package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerSelloutActionCmd;
import org.flowengine.partner.application.cmd.PartnerSelloutCmd;
import org.flowengine.partner.application.cmd.PartnerStoreCloseCmd;
import org.flowengine.partner.application.cmd.PartnerStoreExpandCmd;
import org.flowengine.partner.application.service.FePartnerChannelService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerPosMonthly;
import org.flowengine.partner.domain.entity.FePartnerSelloutOrder;
import org.flowengine.partner.domain.entity.FePartnerTerminalStore;
import org.flowengine.partner.domain.query.FePartnerPosMonthlyQuery;
import org.flowengine.partner.domain.query.FePartnerSelloutOrderQuery;
import org.flowengine.partner.domain.query.FePartnerTerminalStoreQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 渠道门店与报单专项族接口（契约 03 卷 §3.3，路径前缀 /partner/channel）。
 * 20261116-chenweihua：契约无门店 create/update/delete 端点（门店主数据运维导入），
 * 本控制器只承接三个 list 与报单/流转/扩铺/闭店/重开动作。
 * list 直接返回 TableDataInfo（顶层 rows）；动作端点返回 R.ok(成功文案)（msg 字段）。
 * 权限复用迁移 29：三 list→list，sellout→add，其余动作→edit。
 */
@Slf4j
@RestController("partnerChannelController")
@RequestMapping("/partner/channel")
@RequiredArgsConstructor
public class FePartnerChannelController {

    private final FePartnerChannelService channelService;

    @SaCheckPermission("partner:channel:list")
    @GetMapping("/store/list")
    public TableDataInfo<FePartnerTerminalStore> storeList(@RequestParam(defaultValue = "1") int pageNum,
                                                           @RequestParam(defaultValue = "10") int pageSize,
                                                           FePartnerTerminalStoreQuery query) {
        PageResult<FePartnerTerminalStore> result = channelService.storePage(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:channel:list")
    @GetMapping("/sellout/list")
    public TableDataInfo<FePartnerSelloutOrder> selloutList(@RequestParam(defaultValue = "1") int pageNum,
                                                            @RequestParam(defaultValue = "10") int pageSize,
                                                            FePartnerSelloutOrderQuery query) {
        PageResult<FePartnerSelloutOrder> result = channelService.selloutPage(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:channel:list")
    @GetMapping("/pos/list")
    public TableDataInfo<FePartnerPosMonthly> posList(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      FePartnerPosMonthlyQuery query) {
        PageResult<FePartnerPosMonthly> result = channelService.posPage(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    /** 终端报单：{ partnerId, storeId, sku, line, qty, amount }，checkSellout 累积校验 */
    @SaCheckPermission("partner:channel:add")
    @PostMapping("/sellout")
    public R<Void> createSellout(@RequestBody PartnerSelloutCmd cmd) {
        return R.ok(channelService.createSellout(cmd));
    }

    /** 发货：{ id }，仅待发货 */
    @SaCheckPermission("partner:channel:edit")
    @PostMapping("/sellout/ship")
    public R<Void> ship(@RequestBody PartnerSelloutActionCmd cmd) {
        return R.ok(channelService.ship(cmd));
    }

    /** 签收：{ id }，仅已发货 */
    @SaCheckPermission("partner:channel:edit")
    @PostMapping("/sellout/receive")
    public R<Void> receive(@RequestBody PartnerSelloutActionCmd cmd) {
        return R.ok(channelService.receive(cmd));
    }

    /** 退货：{ id, reason }，仅已签收；回写当月 POS returns */
    @SaCheckPermission("partner:channel:edit")
    @PostMapping("/sellout/return")
    public R<Void> returnOrder(@RequestBody PartnerSelloutActionCmd cmd) {
        return R.ok(channelService.returnOrder(cmd));
    }

    /** 扩铺：路径 {id} + body { line }，coveredSkus=min(target,covered+4) */
    @SaCheckPermission("partner:channel:edit")
    @PostMapping("/store/{id}/expand")
    public R<Void> expand(@PathVariable String id, @RequestBody PartnerStoreExpandCmd cmd) {
        return R.ok(channelService.expand(PartnerIds.parse(id), cmd));
    }

    /** 闭店：路径 {id} + body { reason }，原因必填 */
    @SaCheckPermission("partner:channel:edit")
    @PostMapping("/store/{id}/close")
    public R<Void> close(@PathVariable String id, @RequestBody PartnerStoreCloseCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        return R.ok(channelService.close(cmd));
    }

    /** 重开：路径 {id}，闭店/装修中 → 营业中，清闭店原因 */
    @SaCheckPermission("partner:channel:edit")
    @PostMapping("/store/{id}/reopen")
    public R<Void> reopen(@PathVariable String id, @RequestBody PartnerStoreCloseCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        return R.ok(channelService.reopen(cmd));
    }
}
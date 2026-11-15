package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerAsnCmd;
import org.flowengine.partner.application.dto.PartnerDeliveryBriefDTO;
import org.flowengine.partner.application.service.FePartnerFulfillmentService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerAsn;
import org.flowengine.partner.domain.query.FePartnerAsnQuery;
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
 * 发货通用桥接接口（契约 02 卷 §2.1 + 附录 A.22：/partner/delivery 简化形）。
 *
 * <p>与专项 /partner/fulfillment/asn 共用 fe_partner_asn 表与应用服务（无需独立 fe_partner_delivery 表），
 * 列表返回简化投影（poNo/supplier 关联解析 + 状态映射 + 发运合计 + 首行批次），详情返回完整形。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerDeliveryController")
@RequestMapping("/partner/delivery")
@RequiredArgsConstructor
public class FePartnerDeliveryController {

    private final FePartnerFulfillmentService fulfillmentService;

    @SaCheckPermission("partner:delivery:list")
    @GetMapping("/list")
    public TableDataInfo<PartnerDeliveryBriefDTO> list(@RequestParam(defaultValue = "1") int pageNum,
                                                       @RequestParam(defaultValue = "10") int pageSize,
                                                       FePartnerAsnQuery query) {
        PageResult<PartnerDeliveryBriefDTO> result = fulfillmentService.pageDeliveryBrief(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:delivery:query")
    @GetMapping("/{id}")
    public R<FePartnerAsn> detail(@PathVariable String id) {
        return R.ok(fulfillmentService.detailAsn(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:delivery:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerAsnCmd cmd) {
        return R.ok("操作成功", String.valueOf(fulfillmentService.createAsn(cmd)));
    }

    @SaCheckPermission("partner:delivery:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerAsnCmd cmd) {
        fulfillmentService.updateAsn(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:delivery:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        fulfillmentService.removeAsn(PartnerIds.parseList(ids));
        return R.ok();
    }
}
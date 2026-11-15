package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerInvoiceCmd;
import org.flowengine.partner.application.dto.PartnerInvoiceBriefDTO;
import org.flowengine.partner.application.service.FePartnerSettlementService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerInvoice;
import org.flowengine.partner.domain.query.FePartnerInvoiceQuery;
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
 * 发票通用桥接接口（契约 02 卷 §2.1 + 附录 A.25：/partner/invoice 简化形）。
 *
 * <p>与专项 /partner/settlement/invoice 共用 fe_partner_invoice 表与应用服务，
 * 列表返回简化投影（invNo/recNo/supplier/含税金额/税率/三单 ok 标志 + 状态映射
 * registered/matched/mismatched），详情返回完整形。开票校验与专项完全一致。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerInvoiceController")
@RequestMapping("/partner/invoice")
@RequiredArgsConstructor
public class FePartnerInvoiceController {

    private final FePartnerSettlementService settlementService;

    @SaCheckPermission("partner:invoice:list")
    @GetMapping("/list")
    public TableDataInfo<PartnerInvoiceBriefDTO> list(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      FePartnerInvoiceQuery query) {
        PageResult<PartnerInvoiceBriefDTO> result = settlementService.pageInvoiceBrief(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:invoice:query")
    @GetMapping("/{id}")
    public R<FePartnerInvoice> detail(@PathVariable String id) {
        return R.ok(settlementService.detailInvoice(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:invoice:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerInvoiceCmd cmd) {
        return R.ok("操作成功", String.valueOf(settlementService.createInvoice(cmd)));
    }

    @SaCheckPermission("partner:invoice:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerInvoiceCmd cmd) {
        settlementService.updateInvoice(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:invoice:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        settlementService.removeInvoice(PartnerIds.parseList(ids));
        return R.ok();
    }
}
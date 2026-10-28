package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.InvoiceCmd;
import org.flowengine.crm.application.service.InvoiceApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmInvoice;
import org.flowengine.crm.domain.query.InvoiceQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRM 发票接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@RestController("crmInvoiceController")
@RequestMapping("/crm/invoice")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceApplicationService invoiceService;

    /** 发票分页列表 */
    @SaCheckPermission("crm:invoice:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmInvoice>> page(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               InvoiceQuery query) {
        PageResult<FeCrmInvoice> result = invoiceService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 发票列表（下拉选择用） */
    @SaCheckPermission("crm:invoice:list")
    @GetMapping("/list")
    public R<List<FeCrmInvoice>> list(InvoiceQuery query) {
        return R.ok(invoiceService.list(query));
    }

    /** 发票详情 */
    @SaCheckPermission("crm:invoice:query")
    @GetMapping("/{id}")
    public R<FeCrmInvoice> detail(@PathVariable Long id) {
        return R.ok(invoiceService.detail(id));
    }

    /** 新建发票 */
    @SaCheckPermission("crm:invoice:add")
    @PostMapping
    public R<String> create(@RequestBody InvoiceCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))：R.ok(String msg) 重载会把 ID 塞进 msg、data 仍是 null
        return R.ok("操作成功", String.valueOf(invoiceService.create(cmd)));
    }

    /** 修改发票 */
    @SaCheckPermission("crm:invoice:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody InvoiceCmd cmd) {
        invoiceService.update(cmd);
        return R.ok();
    }

    /** 删除发票 */
    @SaCheckPermission("crm:invoice:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        invoiceService.remove(id);
        return R.ok();
    }

    /** 作废发票：只改状态不删数据，开票记录必须留痕 */
    @SaCheckPermission("crm:invoice:edit")
    @PostMapping("/{id}/void")
    public R<Void> voidInvoice(@PathVariable Long id) {
        invoiceService.voidInvoice(id);
        return R.ok();
    }
}

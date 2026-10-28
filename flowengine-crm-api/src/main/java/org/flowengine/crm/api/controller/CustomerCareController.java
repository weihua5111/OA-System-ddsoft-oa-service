package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.CustomerCareCmd;
import org.flowengine.crm.application.cmd.CustomerCareHandleCmd;
import org.flowengine.crm.application.service.CustomerCareApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCustomerCare;
import org.flowengine.crm.domain.query.CustomerCareQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 客户关怀接口。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmCustomerCareController")
@RequestMapping("/crm/customer-care")
@RequiredArgsConstructor
public class CustomerCareController {

    private final CustomerCareApplicationService customerCareService;

    /** 客户关怀分页列表 */
    @SaCheckPermission("crm:customer-care:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmCustomerCare>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    CustomerCareQuery query) {
        PageResult<FeCrmCustomerCare> result = customerCareService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 客户关怀列表（下拉选择用） */
    @SaCheckPermission("crm:customer-care:list")
    @GetMapping("/list")
    public R<List<FeCrmCustomerCare>> list(CustomerCareQuery query) {
        return R.ok(customerCareService.list(query));
    }

    /** 客户关怀详情 */
    @SaCheckPermission("crm:customer-care:query")
    @GetMapping("/{id}")
    public R<FeCrmCustomerCare> detail(@PathVariable Long id) {
        return R.ok(customerCareService.detail(id));
    }

    /** 新建客户关怀 */
    @SaCheckPermission("crm:customer-care:add")
    @PostMapping
    public R<String> create(@RequestBody CustomerCareCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(customerCareService.create(cmd)));
    }

    /** 修改客户关怀 */
    @SaCheckPermission("crm:customer-care:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody CustomerCareCmd cmd) {
        customerCareService.update(cmd);
        return R.ok();
    }

    /** 删除客户关怀 */
    @SaCheckPermission("crm:customer-care:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        customerCareService.remove(id);
        return R.ok();
    }

    /** 处理客户关怀：status 传 handled 已处理 / ignored 已忽略，传 unhandled 表示撤销已处理 */
    @SaCheckPermission("crm:customer-care:edit")
    @PostMapping("/{id}/handle")
    public R<Void> handle(@PathVariable Long id, @RequestBody CustomerCareHandleCmd cmd) {
        customerCareService.handle(id, cmd);
        return R.ok();
    }
}

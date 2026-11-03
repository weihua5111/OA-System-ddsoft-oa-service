package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmProductCategoryTreeVO;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.ProductCmd;
import org.flowengine.crm.application.service.ProductApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmProduct;
import org.flowengine.crm.domain.query.ProductQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 产品主数据接口。
 * 20261031-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 */
@Slf4j
@RestController("crmProductController")
@RequestMapping("/crm/product")
@RequiredArgsConstructor
public class ProductController {

    private final ProductApplicationService productService;

    /** 产品分页列表 */
    @SaCheckPermission("crm:product:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmProduct>> page(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               ProductQuery query) {
        PageResult<FeCrmProduct> result = productService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 产品列表（下拉选择用） */
    @SaCheckPermission("crm:product:list")
    @GetMapping("/list")
    public R<List<FeCrmProduct>> list(ProductQuery query) {
        return R.ok(productService.list(query));
    }

    /** 产品分类树 */
    @SaCheckPermission("crm:product:list")
    @GetMapping("/category/tree")
    public R<List<CrmProductCategoryTreeVO>> categoryTree() {
        return R.ok(productService.categoryTree());
    }

    /** 新建产品 */
    @SaCheckPermission("crm:product:edit")
    @PostMapping
    public R<String> create(@RequestBody ProductCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(productService.create(cmd)));
    }

    /** 修改产品 */
    @SaCheckPermission("crm:product:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody ProductCmd cmd) {
        productService.update(cmd);
        return R.ok();
    }

    /** 删除产品 */
    @SaCheckPermission("crm:product:edit")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        productService.remove(id);
        return R.ok();
    }
}

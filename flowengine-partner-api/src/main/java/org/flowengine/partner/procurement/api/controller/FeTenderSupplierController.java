package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.procurement.application.service.FeTenderSupplierService;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.query.FeTenderSupplierQuery;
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
 * 投标供应商接口（契约 06 卷 §6.5.1 读 + §6.5.3 主档 CRUD）。
 *
 * <p>20261117-chenweihua：create 回新 id（R.ok("操作成功", id)）；删除逻辑删。
 * 权限段 partner:procurement:supplier:list/edit（菜单迁移 60 补）。</p>
 */
@Slf4j
@RestController("tenderSupplierController")
@RequestMapping("/partner/procurement/supplier")
@RequiredArgsConstructor
public class FeTenderSupplierController {

    private final FeTenderSupplierService supplierService;

    @SaCheckPermission("partner:procurement:supplier:list")
    @GetMapping("/list")
    public TableDataInfo<FeTenderSupplier> list(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                FeTenderSupplierQuery query) {
        PageResult<FeTenderSupplier> result = supplierService.pageSupplier(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:procurement:supplier:edit")
    @PostMapping
    public R<String> create(@RequestBody(required = false) FeTenderSupplier entity) {
        return R.ok("操作成功", String.valueOf(supplierService.createSupplier(entity)));
    }

    @SaCheckPermission("partner:procurement:supplier:edit")
    @PutMapping
    public R<Void> update(@RequestBody(required = false) FeTenderSupplier entity) {
        supplierService.updateSupplier(entity);
        return R.ok();
    }

    @SaCheckPermission("partner:procurement:supplier:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        supplierService.deleteSupplier(PartnerIds.parseList(ids));
        return R.ok();
    }
}
package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerStockSnapshotCmd;
import org.flowengine.partner.application.service.FePartnerStockSnapshotService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerStockSnapshot;
import org.flowengine.partner.domain.query.FePartnerStockSnapshotQuery;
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
 * 库存快照通用资源接口（契约 04 卷通用资源 stockSnapshot / 附录 A.53：/partner/stockSnapshot）。
 *
 * <p>20261116-chenweihua：owner 档——列表经 PartnerDataScopeResolver 收敛，
 * 单条操作经 PartnerDocScopeGuard 守卫。list 直接返回 TableDataInfo（顶层 rows）。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerStockSnapshotController")
@RequestMapping("/partner/stockSnapshot")
@RequiredArgsConstructor
public class FePartnerStockSnapshotController {

    private final FePartnerStockSnapshotService stockSnapshotService;

    @SaCheckPermission("partner:stock-snapshot:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerStockSnapshot> list(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      FePartnerStockSnapshotQuery query) {
        PageResult<FePartnerStockSnapshot> result = stockSnapshotService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:stock-snapshot:query")
    @GetMapping("/{id}")
    public R<FePartnerStockSnapshot> detail(@PathVariable String id) {
        return R.ok(stockSnapshotService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:stock-snapshot:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerStockSnapshotCmd cmd) {
        return R.ok("操作成功", String.valueOf(stockSnapshotService.create(cmd)));
    }

    @SaCheckPermission("partner:stock-snapshot:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerStockSnapshotCmd cmd) {
        stockSnapshotService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:stock-snapshot:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        stockSnapshotService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
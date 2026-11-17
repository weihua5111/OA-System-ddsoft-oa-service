package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerStockReportCmd;
import org.flowengine.partner.application.service.FePartnerStockReportService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerStockReport;
import org.flowengine.partner.domain.query.FePartnerStockReportQuery;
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
 * 库存报表通用资源接口（契约 03 卷通用资源 stockReport / 附录 A.40：/partner/stockReport）。
 *
 * <p>20261116-chenweihua：桥接简化形状，通用 CRUD；库存健康度 0–1 校验在服务层。
 * 接口形状统一 GET list / GET {id} / POST / PUT / DELETE；list 直接返回 TableDataInfo（顶层 rows）。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerStockReportController")
@RequestMapping("/partner/stockReport")
@RequiredArgsConstructor
public class FePartnerStockReportController {

    private final FePartnerStockReportService stockReportService;

    @SaCheckPermission("partner:stock-report:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerStockReport> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    FePartnerStockReportQuery query) {
        PageResult<FePartnerStockReport> result = stockReportService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:stock-report:query")
    @GetMapping("/{id}")
    public R<FePartnerStockReport> detail(@PathVariable String id) {
        return R.ok(stockReportService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:stock-report:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerStockReportCmd cmd) {
        return R.ok("操作成功", String.valueOf(stockReportService.create(cmd)));
    }

    @SaCheckPermission("partner:stock-report:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerStockReportCmd cmd) {
        stockReportService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:stock-report:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        stockReportService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}

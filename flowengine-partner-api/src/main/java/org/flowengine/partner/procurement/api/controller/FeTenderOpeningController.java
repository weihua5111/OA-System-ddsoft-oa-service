package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.FeTenderOpeningService;
import org.flowengine.partner.procurement.domain.entity.FeTenderOpening;
import org.flowengine.partner.procurement.domain.query.FeTenderOpeningQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 开标记录接口（契约 06 卷 §6.5.1 只读；开标动作在 lot/open）。
 *
 * <p>20261117-chenweihua：list 直接返回 TableDataInfo（顶层 rows）。
 * 权限段 partner:procurement:opening:list（菜单迁移 60 补）。</p>
 */
@Slf4j
@RestController("tenderOpeningController")
@RequestMapping("/partner/procurement/opening")
@RequiredArgsConstructor
public class FeTenderOpeningController {

    private final FeTenderOpeningService openingService;

    @SaCheckPermission("partner:procurement:opening:list")
    @GetMapping("/list")
    public TableDataInfo<FeTenderOpening> list(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               FeTenderOpeningQuery query) {
        PageResult<FeTenderOpening> result = openingService.pageOpening(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }
}
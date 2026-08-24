package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.MarketAppClassifyService;
import org.flowengine.admin.application.business.service.MarketMajorAppService;
import org.flowengine.admin.application.business.service.MarketQuicklyAppService;
import org.flowengine.admin.domain.model.business.entity.MarketAppClassify;
import org.flowengine.admin.domain.model.business.entity.MarketMajorApp;
import org.flowengine.admin.domain.model.business.entity.MarketQuicklyApp;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 营销应用控制器
 */
@Slf4j
@Validated
@RestController("feBusinessMarketAppController")
@RequestMapping("/fe/business/market-app")
@RequiredArgsConstructor
public class MarketAppController {

    private final MarketAppClassifyService marketAppClassifyService;
    private final MarketMajorAppService marketMajorAppService;
    private final MarketQuicklyAppService marketQuicklyAppService;

    // ==================== Application Classification ====================

    @SaCheckPermission("market:classify:list")
    @GetMapping("/classify/list")
    public R<List<MarketAppClassify>> listClassify() {
        return R.ok(marketAppClassifyService.list());
    }

    @SaCheckPermission("market:classify:list")
    @GetMapping("/classify/show")
    public R<List<MarketAppClassify>> listShowClassify() {
        return R.ok(marketAppClassifyService.listShow());
    }

    @SaCheckPermission("market:classify:list")
    @GetMapping("/classify/tree")
    public R<List<MarketAppClassify>> getClassifyTree() {
        return R.ok(marketAppClassifyService.getTree());
    }

    @SaCheckPermission("market:classify:query")
    @GetMapping("/classify/{id}")
    public R<MarketAppClassify> getClassify(@PathVariable Long id) {
        return R.ok(marketAppClassifyService.getById(id));
    }

    @SaCheckPermission("market:classify:edit")
    @PostMapping("/classify")
    public R<Boolean> saveClassify(@RequestBody MarketAppClassify classify) {
        return R.ok(marketAppClassifyService.saveClassify(classify));
    }

    @SaCheckPermission("market:classify:edit")
    @DeleteMapping("/classify/{id}")
    public R<Boolean> deleteClassify(@PathVariable Long id) {
        return R.ok(marketAppClassifyService.deleteClassify(id));
    }

    // ==================== Major Application ====================

    @SaCheckPermission("market:major:list")
    @GetMapping("/major/list")
    public R<List<MarketMajorApp>> listMajor(@RequestParam(required = false) Long classifyId) {
        return R.ok(marketMajorAppService.listByClassifyId(classifyId));
    }

    @SaCheckPermission("market:major:query")
    @GetMapping("/major/{id}")
    public R<MarketMajorApp> getMajor(@PathVariable Long id) {
        return R.ok(marketMajorAppService.getById(id));
    }

    @SaCheckPermission("market:major:edit")
    @PostMapping("/major")
    public R<Boolean> saveMajor(@RequestBody MarketMajorApp app) {
        return R.ok(marketMajorAppService.saveApp(app));
    }

    @SaCheckPermission("market:major:edit")
    @DeleteMapping("/major/{id}")
    public R<Boolean> deleteMajor(@PathVariable Long id) {
        return R.ok(marketMajorAppService.deleteApp(id));
    }

    // ==================== Quick Application ====================

    @SaCheckPermission("market:quick:list")
    @GetMapping("/quick/list")
    public R<List<MarketQuicklyApp>> listQuick() {
        return R.ok(marketQuicklyAppService.list());
    }

    @SaCheckPermission("market:quick:query")
    @GetMapping("/quick/{id}")
    public R<MarketQuicklyApp> getQuick(@PathVariable Long id) {
        return R.ok(marketQuicklyAppService.getById(id));
    }

    @SaCheckPermission("market:quick:edit")
    @PostMapping("/quick")
    public R<Boolean> saveQuick(@RequestBody MarketQuicklyApp app) {
        return R.ok(marketQuicklyAppService.saveApp(app));
    }

    @SaCheckPermission("market:quick:edit")
    @DeleteMapping("/quick/{id}")
    public R<Boolean> deleteQuick(@PathVariable Long id) {
        return R.ok(marketQuicklyAppService.deleteApp(id));
    }
}

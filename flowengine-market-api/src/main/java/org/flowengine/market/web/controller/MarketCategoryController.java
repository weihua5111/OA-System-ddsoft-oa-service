package org.flowengine.market.web.controller;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.market.application.category.service.MarketCategoryService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.flowengine.market.application.common.vo.MarketCategoryVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 分类信息Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/market/category")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketCategoryController {

    private final MarketCategoryService categoryService;

    /**
     * 获取分类列表（按模块）
     *
     * @param module 模块标识
     * @return 分类列表
     */
    @GetMapping("/list")
    @RateLimiter(name = "market:category:list")
    public R<List<MarketCategoryVO>> list(@RequestParam String module) {
        long start = System.currentTimeMillis();
        List<MarketCategoryVO> result = categoryService.getCategoryList(module);
        log.info("[Performance] CategoryList API, module={}, cost={}ms", module, System.currentTimeMillis() - start);
        return R.ok(result);
    }

    /**
     * 获取所有分类
     *
     * @return 所有分类列表
     */
    @GetMapping("/all")
    @RateLimiter(name = "market:category:all")
    public R<?> all() {
        return R.ok(categoryService.getAllCategories());
    }
}

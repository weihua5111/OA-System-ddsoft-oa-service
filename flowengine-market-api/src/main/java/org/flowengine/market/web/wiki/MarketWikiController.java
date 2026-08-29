package org.flowengine.market.web.wiki;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.market.application.wiki.service.MarketWikiService;
import org.flowengine.market.common.MarketConstants;
import org.flowengine.market.infrastructure.persistence.MarketWikiEntryPO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 百科词条Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/wiki/entry")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketWikiController {

    private final MarketWikiService wikiService;

    // ==================== 词条列表 ====================

    /**
     * 分页查询词条列表
     */
    @GetMapping("/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {

        long start = System.currentTimeMillis();
        IPage<MarketWikiEntryPO> page = wikiService.findWikiPage(keyword, categoryId, pageNo, pageSize);
        log.info("[Performance] WikiList API, keyword={}, cost={}ms", keyword, System.currentTimeMillis() - start);
        return R.ok(page);
    }

    /**
     * 词条详情
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> detail(@PathVariable String id) {
        return R.ok(wikiService.findWikiDetail(id));
    }

    // ==================== 词条CRUD ====================

    /**
     * 创建词条
     */
    @PostMapping("/create")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> create(@RequestBody MarketWikiEntryPO wikiEntry) {
        long start = System.currentTimeMillis();
        String id = wikiService.createWikiEntry(wikiEntry, getCurrentUserId());
        log.info("[Performance] CreateWiki API, cost={}ms", System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 更新词条
     */
    @PutMapping("/update/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> update(@PathVariable String id, @RequestBody MarketWikiEntryPO wikiEntry) {
        wikiService.updateWikiEntry(id, wikiEntry);
        return R.ok();
    }

    /**
     * 删除词条
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> delete(@PathVariable String id) {
        wikiService.deleteWikiEntry(id);
        return R.ok();
    }

    // ==================== 收藏 ====================

    /**
     * 收藏词条
     */
    @PostMapping("/favorite/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> favorite(@PathVariable String id) {
        wikiService.favoriteWiki(id);
        return R.ok();
    }

    /**
     * 取消收藏词条
     */
    @PostMapping("/unfavorite/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> unfavorite(@PathVariable String id) {
        wikiService.unfavoriteWiki(id);
        return R.ok();
    }

    // ==================== 分类 ====================

    /**
     * 百科分类列表
     */
    @GetMapping("/category/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> categoryList() {
        return R.ok(wikiService.findCategoryList());
    }

    // ==================== Sa-Token 用户认证 ====================

    /**
     * 获取当前登录用户ID（Sa-Token）
     */
    private String getCurrentUserId() {
        try {
            if (StpUtil.isLogin()) {
                return StpUtil.getLoginIdAsString();
            }
        } catch (Exception e) {
            log.debug("[Market] 获取当前用户ID失败: {}", e.getMessage());
        }
        return "1"; // 未登录默认返回1
    }
}

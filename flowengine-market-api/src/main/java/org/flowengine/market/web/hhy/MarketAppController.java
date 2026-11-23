package org.flowengine.market.web.hhy;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.market.application.hhy.service.MarketAppService;
import org.flowengine.market.common.MarketConstants;
import org.flowengine.market.infrastructure.persistence.MarketAppPO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 应用市场Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/hhy/app")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketAppController {

    private final MarketAppService appService;

    // ==================== 应用列表 ====================

    /**
     * 分页查询应用列表
     */
    @GetMapping("/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String appType,
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {

        long start = System.currentTimeMillis();
        IPage<MarketAppPO> page = appService.findAppPage(keyword, categoryId, appType, pageNo, pageSize);
        log.info("[Performance] AppList API, keyword={}, cost={}ms", keyword, System.currentTimeMillis() - start);
        return R.ok(page);
    }

    /**
     * 应用详情
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> detail(@PathVariable String id) {
        return R.ok(appService.findAppDetail(id));
    }

    // ==================== 应用CRUD ====================

    /**
     * 创建应用
     */
    @PostMapping("/create")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> create(@RequestBody MarketAppPO app) {
        long start = System.currentTimeMillis();
        String id = appService.createApp(app, getCurrentUserId());
        log.info("[Performance] CreateApp API, cost={}ms", System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 更新应用
     */
    @PutMapping("/update/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> update(@PathVariable String id, @RequestBody MarketAppPO app) {
        appService.updateApp(id, app);
        return R.ok();
    }

    /**
     * 删除应用
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> delete(@PathVariable String id) {
        appService.deleteApp(id);
        return R.ok();
    }

    // ==================== 下载 ====================

    /**
     * 下载应用
     */
    @PostMapping("/download/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> download(@PathVariable String id) {
        appService.downloadApp(id);
        return R.ok();
    }

    // ==================== 分类 ====================

    /**
     * 应用分类列表
     */
    @GetMapping("/category/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> categoryList() {
        return R.ok(appService.findCategoryList());
    }

    /**
     * 应用排行榜（type = download / rating）
     */
    @GetMapping("/ranking")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> ranking(
            @RequestParam(required = false, defaultValue = "download") String type,
            @RequestParam(required = false, defaultValue = "10") int pageSize) {
        return R.ok(Map.of("list", appService.findRanking(type, pageSize)));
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

package org.flowengine.market.web.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.market.application.service.MarketTenderService;
import org.flowengine.market.common.MarketConstants;
import org.flowengine.market.infrastructure.persistence.MarketTenderPO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 招标信息Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/market/tender")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketTenderController {

    private final MarketTenderService tenderService;

    // ==================== 招标列表 ====================

    /**
     * 分页查询招标列表
     */
    @GetMapping("/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) String industry,
            @RequestParam(required = false) String status,
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {

        long start = System.currentTimeMillis();
        IPage<MarketTenderPO> page = tenderService.findTenderPage(keyword, region, industry, status, pageNo, pageSize);
        log.info("[Performance] TenderList API, keyword={}, cost={}ms", keyword, System.currentTimeMillis() - start);
        return R.ok(page);
    }

    /**
     * 招标详情
     */
    @GetMapping("/detail/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> detail(@PathVariable String id) {
        return R.ok(tenderService.findTenderDetail(id));
    }

    // ==================== 招标CRUD ====================

    /**
     * 创建招标
     */
    @PostMapping("/publish")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> publish(@RequestBody MarketTenderPO tender) {
        long start = System.currentTimeMillis();
        String id = tenderService.createTender(tender, getCurrentUserId());
        log.info("[Performance] PublishTender API, cost={}ms", System.currentTimeMillis() - start);
        return R.ok(id);
    }

    /**
     * 更新招标
     */
    @PutMapping("/update/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> update(@PathVariable String id, @RequestBody MarketTenderPO tender) {
        tenderService.updateTender(id, tender);
        return R.ok();
    }

    /**
     * 删除招标
     */
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> delete(@PathVariable String id) {
        tenderService.deleteTender(id);
        return R.ok();
    }

    // ==================== 收藏 ====================

    /**
     * 收藏招标
     */
    @PostMapping("/favorite/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> favorite(@PathVariable String id) {
        tenderService.favoriteTender(id, getCurrentUserId());
        return R.ok();
    }

    /**
     * 取消收藏招标
     */
    @PostMapping("/unfavorite/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> unfavorite(@PathVariable String id) {
        tenderService.unfavoriteTender(id, getCurrentUserId());
        return R.ok();
    }

    /**
     * 我的收藏列表
     */
    @GetMapping("/favorites/my")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<?> myFavorites(
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        return R.ok(tenderService.findMyFavorites(getCurrentUserId(), pageNo, pageSize));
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

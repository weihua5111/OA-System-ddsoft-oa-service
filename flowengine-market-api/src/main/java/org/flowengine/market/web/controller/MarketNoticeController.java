package org.flowengine.market.web.controller;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.result.PageResult;
import org.flowengine.market.application.common.vo.MarketNoticeVO;
import org.flowengine.market.application.notice.service.MarketNoticeService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

/**
 * 公告信息Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/market/notice")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketNoticeController {

    private final MarketNoticeService noticeService;

    /**
     * 分页查询公告列表
     *
     * @param type     公告类型（可选）
     * @param pageNum  页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    @GetMapping("/list")
    @RateLimiter(name = "market:notice:list", fallbackMethod = "listFallback")
    public R<PageResult<MarketNoticeVO>> list(
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {

        long start = System.currentTimeMillis();
        PageResult<MarketNoticeVO> result = noticeService.getNoticePage(type, pageNum, pageSize);
        log.info("[Performance] NoticeList API, type={}, cost={}ms", type, System.currentTimeMillis() - start);
        return R.ok(result);
    }

    /**
     * 获取公告详情
     *
     * @param id 公告ID
     * @return 公告详情
     */
    @GetMapping("/{id}")
    @RateLimiter(name = "market:notice:detail", fallbackMethod = "detailFallback")
    public R<MarketNoticeVO> detail(@PathVariable String id) {
        long start = System.currentTimeMillis();
        MarketNoticeVO result = noticeService.getNoticeDetail(id);
        log.info("[Performance] NoticeDetail API, id={}, cost={}ms", id, System.currentTimeMillis() - start);

        if (result == null) {
            return R.fail("公告不存在");
        }
        return R.ok(result);
    }

    /**
     * 获取所有公告（不限类型）
     *
     * @return 公告列表
     */
    @GetMapping("/all")
    @RateLimiter(name = "market:notice:all")
    public R<?> all() {
        return R.ok(noticeService.getAllNotices());
    }

    // ==================== 限流降级方法 ====================

    public R<PageResult<MarketNoticeVO>> listFallback(String type, int pageNum, int pageSize, Throwable t) {
        log.warn("[Market] NoticeList 触发限流, type={}, error={}", type, t.getMessage());
        return R.fail("请求过于频繁，请稍后重试");
    }

    public R<MarketNoticeVO> detailFallback(String id, Throwable t) {
        log.warn("[Market] NoticeDetail 触发限流, id={}, error={}", id, t.getMessage());
        return R.fail("请求过于频繁，请稍后重试");
    }
}

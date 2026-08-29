package org.flowengine.market.web.controller;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.market.application.common.vo.BookRankingVO;
import org.flowengine.market.application.common.vo.ContributorVO;
import org.flowengine.market.application.ranking.service.MarketRankingService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 排行榜信息Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/market/ranking")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketRankingController {

    private final MarketRankingService rankingService;

    /**
     * 获取图书排行榜
     *
     * @param limit 限制数量
     * @return 图书排行列表
     */
    @GetMapping("/book")
    @RateLimiter(name = "market:ranking:book")
    public R<List<BookRankingVO>> bookRanking(
            @RequestParam(required = false, defaultValue = "hot") String type,
            @RequestParam(defaultValue = "10") int limit) {
        long start = System.currentTimeMillis();
        List<BookRankingVO> result = rankingService.getBookRanking(type, limit);
        log.info("[Performance] BookRanking API, type={}, limit={}, cost={}ms", type, limit, System.currentTimeMillis() - start);
        return R.ok(result);
    }

    /**
     * 获取贡献者排行
     *
     * @param module 模块标识
     * @param limit  限制数量
     * @return 贡献者排行列表
     */
    @GetMapping("/contributor")
    @RateLimiter(name = "market:ranking:contributor")
    public R<List<ContributorVO>> contributorRanking(
            @RequestParam String module,
            @RequestParam(defaultValue = "10") int limit) {

        long start = System.currentTimeMillis();
        List<ContributorVO> result = rankingService.getContributorRanking(module, limit);
        log.info("[Performance] ContributorRanking API, module={}, limit={}, cost={}ms",
                module, limit, System.currentTimeMillis() - start);
        return R.ok(result);
    }
}

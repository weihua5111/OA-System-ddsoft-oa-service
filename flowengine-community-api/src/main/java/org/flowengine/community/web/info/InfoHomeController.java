package org.flowengine.community.web.info;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.info.dto.InfoArticleQueryDTO;
import org.flowengine.community.application.info.service.InfoArticleService;
import org.flowengine.community.application.info.service.InfoColumnService;
import org.flowengine.community.application.info.service.InfoInteractionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 信息平台门户聚合接口（首页：轮播/热门/栏目树/公告/未读数）
 * <p>
 * 一次请求聚合门户首屏所需数据，减少前端并发请求数；
 * 各子项均为只读查询，未登录时可匿名访问（可见范围由 Service 层控制）。
 *
 */
@RestController
@RequestMapping("/fe/info-c/home")
@SaCheckLogin
public class InfoHomeController {

    private final InfoArticleService articleService;
    private final InfoColumnService columnService;
    private final InfoInteractionService interactionService;

    public InfoHomeController(InfoArticleService articleService,
                              InfoColumnService columnService,
                              InfoInteractionService interactionService) {
        this.articleService = articleService;
        this.columnService = columnService;
        this.interactionService = interactionService;
    }

    /**
     * 门户首页聚合数据
     */
    @GetMapping("/index")
    @RateLimiter(name = "communityCommonLimiter")
    public R<Map<String, Object>> index() {
        Map<String, Object> data = new HashMap<>(4);
        // 轮播（4条）与热门（10条）
        data.put("bannerList", articleService.banner(4));
        data.put("hotList", articleService.hot(10));
        // 栏目树 + 分类
        data.put("columnList", columnService.listColumns());
        // 未读公告/消息数
        data.put("unreadNotice", interactionService.unreadNoticeCount(LoginHelper.getUserIdStr()));
        return R.ok(data);
    }

    /**
     * 门户筛选列表（标题关键字/栏目/分类/视频/专题）
     */
    @GetMapping("/articles")
    @RateLimiter(name = "communityArticleQueryLimiter")
    public R<?> articles(InfoArticleQueryDTO query) {
        // 门户查询使用当前登录用户做可见范围过滤（未登录传 null 只可见全员文章）
        return R.ok(articleService.page(query, LoginHelper.getUserIdStr()));
    }

    /**
     * 热门文章
     */
    @GetMapping("/hot")
    @RateLimiter(name = "communityArticleQueryLimiter")
    public R<List<?>> hot(@RequestParam(defaultValue = "10") int limit) {
        return R.ok(articleService.hot(limit));
    }

    /**
     * 栏目树
     */
    @GetMapping("/columns")
    @RateLimiter(name = "communityCommonLimiter")
    public R<?> columns() {
        return R.ok(columnService.listColumns());
    }

    /**
     * 公告/消息列表（用户个人消息 + 全员公告）
     */
    @GetMapping("/notices")
    @RateLimiter(name = "communityCommonLimiter")
    public R<?> notices() {
        return R.ok(interactionService.listNotice(LoginHelper.getUserIdStr()));
    }
}
/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.satoken.utils.LoginHelper
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.application.community.service.CommunityService
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.community;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import lombok.Generated;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.community.service.CommunityService;
import org.flowengine.community.config.CommunityIdempotentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value={"/fe/community-c/ebook"})
public class CommunityEbookController {
    private static final Logger log = LoggerFactory.getLogger(CommunityEbookController.class);
    private final CommunityService communityService;
    private final CommunityIdempotentService idempotentService;
    private final ThreadPoolTaskExecutor communityTaskExecutor;

    @GetMapping(value={"/list"})
    @RateLimiter(name="communityEbookListLimiter", fallbackMethod="listFallback")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) String categoryId, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        long startTime = System.currentTimeMillis();
        Map result = this.communityService.findEbookPage(keyword, categoryId, pageNo, pageSize);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Ebook] \u7535\u5b50\u4e66\u5217\u8868\u67e5\u8be2\u6210\u529f, keyword={}, categoryId={}, pageNo={}, duration={}ms", new Object[]{keyword, categoryId, pageNo, duration});
        return R.ok((Object)result);
    }

    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="communityEbookDetailLimiter", fallbackMethod="detailFallback")
    public R<?> detail(@PathVariable Long id) {
        long startTime = System.currentTimeMillis();
        Map result = this.communityService.getEbookDetail(id);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Ebook] \u7535\u5b50\u4e66\u8be6\u60c5\u67e5\u8be2\u6210\u529f, id={}, duration={}ms", (Object)id, (Object)duration);
        return R.ok((Object)result);
    }

    @GetMapping(value={"/chapter/list/{ebookId}"})
    @RateLimiter(name="communityEbookChapterListLimiter", fallbackMethod="chapterListFallback")
    public R<?> chapterList(@PathVariable Long ebookId) {
        long startTime = System.currentTimeMillis();
        Map result = this.communityService.getEbookChapterList(ebookId);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Ebook] \u7535\u5b50\u4e66\u7ae0\u8282\u5217\u8868\u67e5\u8be2\u6210\u529f, ebookId={}, duration={}ms", (Object)ebookId, (Object)duration);
        return R.ok((Object)result);
    }

    @GetMapping(value={"/chapter/content/{chapterId}"})
    @RateLimiter(name="communityEbookChapterContentLimiter", fallbackMethod="chapterContentFallback")
    public R<?> chapterContent(@PathVariable Long chapterId) {
        long startTime = System.currentTimeMillis();
        Map result = this.communityService.getEbookChapterContent(chapterId);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Ebook] \u7ae0\u8282\u5185\u5bb9\u67e5\u8be2\u6210\u529f, chapterId={}, duration={}ms", (Object)chapterId, (Object)duration);
        CompletableFuture.runAsync(() -> this.communityService.preloadAdjacentChapters(chapterId), (Executor)this.communityTaskExecutor);
        return R.ok((Object)result);
    }

    @GetMapping(value={"/shelf/my"})
    @RateLimiter(name="communityEbookShelfLimiter", fallbackMethod="shelfFallback")
    public R<?> myShelf() {
        String userId = LoginHelper.getUserId().toString();
        long startTime = System.currentTimeMillis();
        Map result = this.communityService.getMyShelf(userId);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Ebook] \u6211\u7684\u4e66\u67b6\u67e5\u8be2\u6210\u529f, userId={}, duration={}ms", (Object)userId, (Object)duration);
        return R.ok((Object)result);
    }

    @GetMapping(value={"/favorites/my"})
    @RateLimiter(name="communityEbookFavoritesLimiter")
    public R<?> myFavorites() {
        String userId = LoginHelper.getUserId().toString();
        long startTime = System.currentTimeMillis();
        List result = this.communityService.getMyFavorites(userId);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Ebook] \u6211\u7684\u6536\u85cf\u67e5\u8be2\u6210\u529f, userId={}, duration={}ms", (Object)userId, (Object)duration);
        return R.ok((Object)result);
    }

    @PostMapping(value={"/shelf/add"})
    @RateLimiter(name="communityEbookShelfAddLimiter", fallbackMethod="addToShelfFallback")
    public R<?> addToShelf(@RequestParam Long ebookId) {
        String userId = LoginHelper.getUserId().toString();
        long startTime = System.currentTimeMillis();
        String idempotentKey = "ebook:shelf:add:" + userId + ":" + ebookId;
        if (!this.idempotentService.tryAcquire(idempotentKey, 5)) {
            log.warn("[Ebook] \u6dfb\u52a0\u5230\u4e66\u67b6\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41, userId={}, ebookId={}", (Object)userId, (Object)ebookId);
            return R.fail((String)"\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
        }
        String lockKey = "ebook:shelf:lock:add:" + userId + ":" + ebookId;
        boolean success = this.communityService.addToShelfWithLock(ebookId, userId, lockKey);
        long duration = System.currentTimeMillis() - startTime;
        if (success) {
            log.info("[Ebook] \u6dfb\u52a0\u5230\u4e66\u67b6\u6210\u529f, userId={}, ebookId={}, duration={}ms", new Object[]{userId, ebookId, duration});
            CompletableFuture.runAsync(() -> this.communityService.evictShelfCache(userId), (Executor)this.communityTaskExecutor);
            return R.ok();
        }
        log.warn("[Ebook] \u6dfb\u52a0\u5230\u4e66\u67b6\u5931\u8d25, userId={}, ebookId={}, duration={}ms", new Object[]{userId, ebookId, duration});
        return R.fail((String)"\u6dfb\u52a0\u5931\u8d25\uff0c\u7535\u5b50\u4e66\u53ef\u80fd\u5df2\u5728\u4e66\u67b6\u4e2d");
    }

    @PostMapping(value={"/shelf/remove"})
    @RateLimiter(name="communityEbookShelfRemoveLimiter")
    public R<?> removeFromShelf(@RequestParam Long ebookId) {
        String userId = LoginHelper.getUserId().toString();
        long startTime = System.currentTimeMillis();
        String idempotentKey = "ebook:shelf:remove:" + userId + ":" + ebookId;
        if (!this.idempotentService.tryAcquire(idempotentKey, 5)) {
            log.warn("[Ebook] \u4ece\u4e66\u67b6\u79fb\u9664\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41, userId={}, ebookId={}", (Object)userId, (Object)ebookId);
            return R.fail((String)"\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
        }
        String lockKey = "ebook:shelf:lock:remove:" + userId + ":" + ebookId;
        boolean success = this.communityService.removeFromShelfWithLock(ebookId, userId, lockKey);
        long duration = System.currentTimeMillis() - startTime;
        if (success) {
            log.info("[Ebook] \u4ece\u4e66\u67b6\u79fb\u9664\u6210\u529f, userId={}, ebookId={}, duration={}ms", new Object[]{userId, ebookId, duration});
            CompletableFuture.runAsync(() -> this.communityService.evictShelfCache(userId), (Executor)this.communityTaskExecutor);
            return R.ok();
        }
        log.warn("[Ebook] \u4ece\u4e66\u67b6\u79fb\u9664\u5931\u8d25, userId={}, ebookId={}, duration={}ms", new Object[]{userId, ebookId, duration});
        return R.fail((String)"\u79fb\u9664\u5931\u8d25");
    }

    @PostMapping(value={"/shelf/progress"})
    @RateLimiter(name="communityEbookProgressLimiter")
    public R<?> updateProgress(@RequestParam Long chapterId, @RequestParam int progress) {
        String userId = LoginHelper.getUserId().toString();
        long startTime = System.currentTimeMillis();
        CompletableFuture.runAsync(() -> this.communityService.updateReadProgress(chapterId, progress, userId), (Executor)this.communityTaskExecutor);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Ebook] \u66f4\u65b0\u9605\u8bfb\u8fdb\u5ea6\u6210\u529f, chapterId={}, progress={}, userId={}, duration={}ms", new Object[]{chapterId, progress, userId, duration});
        return R.ok();
    }

    @PostMapping(value={"/favorite/{ebookId}"})
    @RateLimiter(name="communityEbookFavoriteLimiter", fallbackMethod="favoriteFallback")
    public R<?> favorite(@PathVariable Long ebookId) {
        String userId = LoginHelper.getUserId().toString();
        long startTime = System.currentTimeMillis();
        String idempotentKey = "ebook:favorite:" + userId + ":" + ebookId;
        if (!this.idempotentService.tryAcquire(idempotentKey, 5)) {
            log.warn("[Ebook] \u6536\u85cf\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41, userId={}, ebookId={}", (Object)userId, (Object)ebookId);
            return R.fail((String)"\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
        }
        String lockKey = "ebook:lock:favorite:" + userId + ":" + ebookId;
        boolean success = this.communityService.favoriteEbookWithLock(ebookId, userId, lockKey);
        long duration = System.currentTimeMillis() - startTime;
        if (success) {
            log.info("[Ebook] \u6536\u85cf\u6210\u529f, userId={}, ebookId={}, duration={}ms", new Object[]{userId, ebookId, duration});
            CompletableFuture.runAsync(() -> this.communityService.evictFavoriteCache(userId), (Executor)this.communityTaskExecutor);
            return R.ok();
        }
        log.warn("[Ebook] \u6536\u85cf\u5931\u8d25, userId={}, ebookId={}, duration={}ms", new Object[]{userId, ebookId, duration});
        return R.fail((String)"\u6536\u85cf\u5931\u8d25");
    }

    @PostMapping(value={"/unfavorite/{ebookId}"})
    @RateLimiter(name="communityEbookUnfavoriteLimiter")
    public R<?> unfavorite(@PathVariable Long ebookId) {
        String userId = LoginHelper.getUserId().toString();
        long startTime = System.currentTimeMillis();
        String idempotentKey = "ebook:unfavorite:" + userId + ":" + ebookId;
        if (!this.idempotentService.tryAcquire(idempotentKey, 5)) {
            log.warn("[Ebook] \u53d6\u6d88\u6536\u85cf\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41, userId={}, ebookId={}", (Object)userId, (Object)ebookId);
            return R.fail((String)"\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
        }
        String lockKey = "ebook:lock:unfavorite:" + userId + ":" + ebookId;
        boolean success = this.communityService.unfavoriteEbookWithLock(ebookId, userId, lockKey);
        long duration = System.currentTimeMillis() - startTime;
        if (success) {
            log.info("[Ebook] \u53d6\u6d88\u6536\u85cf\u6210\u529f, userId={}, ebookId={}, duration={}ms", new Object[]{userId, ebookId, duration});
            CompletableFuture.runAsync(() -> this.communityService.evictFavoriteCache(userId), (Executor)this.communityTaskExecutor);
            return R.ok();
        }
        log.warn("[Ebook] \u53d6\u6d88\u6536\u85cf\u5931\u8d25, userId={}, ebookId={}, duration={}ms", new Object[]{userId, ebookId, duration});
        return R.fail((String)"\u53d6\u6d88\u6536\u85cf\u5931\u8d25");
    }

    public R<?> listFallback(String keyword, String categoryId, int pageNo, int pageSize, Throwable ex) {
        log.warn("[Ebook] \u7535\u5b50\u4e66\u5217\u8868\u9650\u6d41\u89e6\u53d1, keyword={}, categoryId={}", (Object)keyword, (Object)categoryId);
        return R.fail((String)"\u7cfb\u7edf\u7e41\u5fd9\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    public R<?> detailFallback(Long id, Throwable ex) {
        log.warn("[Ebook] \u7535\u5b50\u4e66\u8be6\u60c5\u9650\u6d41\u89e6\u53d1, id={}", (Object)id);
        return R.fail((String)"\u7cfb\u7edf\u7e41\u5fd9\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    public R<?> chapterListFallback(Long ebookId, Throwable ex) {
        log.warn("[Ebook] \u7535\u5b50\u4e66\u7ae0\u8282\u5217\u8868\u9650\u6d41\u89e6\u53d1, ebookId={}", (Object)ebookId);
        return R.fail((String)"\u7cfb\u7edf\u7e41\u5fd9\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    public R<?> chapterContentFallback(Long chapterId, Throwable ex) {
        log.warn("[Ebook] \u7ae0\u8282\u5185\u5bb9\u9650\u6d41\u89e6\u53d1, chapterId={}", (Object)chapterId);
        return R.fail((String)"\u7cfb\u7edf\u7e41\u5fd9\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    public R<?> shelfFallback(Throwable ex) {
        log.warn("[Ebook] \u6211\u7684\u4e66\u67b6\u9650\u6d41\u89e6\u53d1");
        return R.fail((String)"\u7cfb\u7edf\u7e41\u5fd9\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    public R<?> addToShelfFallback(Long ebookId, Throwable ex) {
        log.warn("[Ebook] \u6dfb\u52a0\u5230\u4e66\u67b6\u9650\u6d41\u89e6\u53d1, ebookId={}", (Object)ebookId);
        return R.fail((String)"\u7cfb\u7edf\u7e41\u5fd9\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    public R<?> favoriteFallback(Long ebookId, Throwable ex) {
        log.warn("[Ebook] \u6536\u85cf\u9650\u6d41\u89e6\u53d1, ebookId={}", (Object)ebookId);
        return R.fail((String)"\u7cfb\u7edf\u7e41\u5fd9\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    @Generated
    public CommunityEbookController(CommunityService communityService, CommunityIdempotentService idempotentService, ThreadPoolTaskExecutor communityTaskExecutor) {
        this.communityService = communityService;
        this.idempotentService = idempotentService;
        this.communityTaskExecutor = communityTaskExecutor;
    }
}

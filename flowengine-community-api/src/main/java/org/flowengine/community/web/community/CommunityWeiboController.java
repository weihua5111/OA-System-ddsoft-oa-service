/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  jakarta.validation.Valid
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
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestHeader
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.community;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.community.dto.WeiboPublishDTO;
import org.flowengine.community.application.community.service.CommunityService;
import org.flowengine.community.config.CommunityIdempotentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckLogin;

@RestController(value="flowengineCommunityWeiboController")
@RequestMapping(value={"/fe/community-c/weibo"})
@SaCheckLogin
public class CommunityWeiboController {
    private static final Logger log = LoggerFactory.getLogger(CommunityWeiboController.class);
    private final CommunityService communityService;
    private final CommunityIdempotentService idempotentService;
    private final ThreadPoolTaskExecutor communityTaskExecutor;

    @GetMapping(value={"/list"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) String topicId, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        Map result = this.communityService.findWeiboPublicPage(keyword, topicId, pageNo, pageSize);
        log.info("[Performance] WeiboList API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)result);
    }

    @GetMapping(value={"/my"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> myList(@RequestParam(required=false) String keyword, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        String userId = LoginHelper.getUserId().toString();
        return R.ok((Object)this.communityService.findWeiboMyPage(userId, keyword, pageNo, pageSize));
    }

    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="communityArticleQueryLimiter")
    public R<?> detail(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        this.communityTaskExecutor.execute(() -> this.communityService.increaseWeiboViewCountAsync(id));
        return R.ok((Object)this.communityService.getWeiboDetail(id, userId));
    }

    @GetMapping(value={"/user/{userId}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> userPage(@PathVariable String userId, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        return R.ok((Object)this.communityService.getWeiboUserPage(userId, pageNo, pageSize));
    }

    @PostMapping(value={"/publish"})
    @RateLimiter(name="communityArticleCreateLimiter")
    public R<?> publish(@Valid @RequestBody WeiboPublishDTO dto, @RequestHeader(value="Idempotent-Token", required=false) String token) {
        if (token != null && !token.isBlank() && !this.idempotentService.validateAndConsumeToken("weibo:publish:" + token)) {
            return R.fail((int)500, (String)"\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
        }
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        return R.ok((Object)this.communityService.publishWeibo(dto, userId, userName, null));
    }

    @PostMapping(value={"/delete/{id}"})
    public R<?> delete(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        return this.communityService.deleteWeibo(id, userId) ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25\uff0c\u4ec5\u53ef\u5220\u9664\u81ea\u5df1\u7684\u5fae\u535a");
    }

    @PostMapping(value={"/like/{id}"})
    public R<?> like(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        return R.ok((Object)this.communityService.toggleWeiboLike(id, userId));
    }

    @PostMapping(value={"/comment"})
    @RateLimiter(name="communityCommentLimiter")
    public R<?> comment(@RequestParam Long weiboId, @RequestParam String content) {
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        return R.ok((Object)this.communityService.publishWeiboComment(weiboId, content, userId, userName, null));
    }

    @GetMapping(value={"/comment/list/{weiboId}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> commentList(@PathVariable Long weiboId, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        return R.ok((Object)this.communityService.findWeiboCommentPage(weiboId, pageNo, pageSize));
    }

    @Generated
    public CommunityWeiboController(CommunityService communityService, CommunityIdempotentService idempotentService, ThreadPoolTaskExecutor communityTaskExecutor) {
        this.communityService = communityService;
        this.idempotentService = idempotentService;
        this.communityTaskExecutor = communityTaskExecutor;
    }
}

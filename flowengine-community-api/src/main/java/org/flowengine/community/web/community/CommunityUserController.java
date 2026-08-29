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
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.community;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import java.util.List;
import lombok.Generated;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.community.service.CommunityService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value={"/fe/community-c/user"})
public class CommunityUserController {
    private static final Logger log = LoggerFactory.getLogger(CommunityUserController.class);
    private final CommunityService communityService;

    @GetMapping(value={"/info/{userId}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> info(@PathVariable String userId) {
        return R.ok((Object)this.communityService.getUserInfo(userId));
    }

    @GetMapping(value={"/info/me"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> myInfo() {
        String userId = LoginHelper.getUserId().toString();
        return R.ok((Object)this.communityService.getUserInfo(userId));
    }

    @PostMapping(value={"/follow/{followUserId}"})
    public R<?> follow(@PathVariable String followUserId, @RequestParam String followUserName) {
        String userId = LoginHelper.getUserId().toString();
        return this.communityService.followUser(userId, followUserId, followUserName) ? R.ok() : R.fail((String)"\u5173\u6ce8\u5931\u8d25");
    }

    @PostMapping(value={"/unfollow/{followUserId}"})
    public R<?> unfollow(@PathVariable String followUserId) {
        String userId = LoginHelper.getUserId().toString();
        Boolean result = this.communityService.unfollowUser(userId, followUserId);
        return result != null && result != false ? R.ok() : R.fail((String)"\u53d6\u6d88\u5173\u6ce8\u5931\u8d25");
    }

    @GetMapping(value={"/follow/list"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> followList() {
        String userId = LoginHelper.getUserId().toString();
        return R.ok((Object)this.communityService.getFollowList(userId));
    }

    @GetMapping(value={"/fans/list"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> fansList() {
        String userId = LoginHelper.getUserId().toString();
        return R.ok((Object)this.communityService.getFansList(userId));
    }

    @GetMapping(value={"/notice/list"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> noticeList(@RequestParam(required=false, defaultValue="0") String isRead, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        String userId = LoginHelper.getUserId().toString();
        return R.ok((Object)this.communityService.findNoticePage(userId, isRead, pageNo, pageSize));
    }

    @GetMapping(value={"/notice/unread/count"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> unreadCount() {
        String userId = LoginHelper.getUserId().toString();
        return R.ok((Object)this.communityService.getUnreadNoticeCount(userId));
    }

    @PostMapping(value={"/notice/read"})
    public R<?> markRead(@RequestBody List<Long> ids) {
        return R.ok((Object)this.communityService.batchMarkNoticeAsRead(ids));
    }

    @Generated
    public CommunityUserController(CommunityService communityService) {
        this.communityService = communityService;
    }
}

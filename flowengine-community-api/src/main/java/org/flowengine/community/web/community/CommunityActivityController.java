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
import jakarta.validation.Valid;
import lombok.Generated;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.community.dto.ActivityCreateDTO;
import org.flowengine.community.application.community.dto.ActivityRegistrationDTO;
import org.flowengine.community.application.community.service.CommunityService;
import org.flowengine.community.config.CommunityIdempotentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckLogin;

@RestController
@RequestMapping(value={"/fe/community-c/activity"})
@SaCheckLogin
public class CommunityActivityController {
    private static final Logger log = LoggerFactory.getLogger(CommunityActivityController.class);
    private final CommunityService communityService;
    private final CommunityIdempotentService idempotentService;

    @GetMapping(value={"/list"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) String status, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        return R.ok((Object)this.communityService.findActivityPage(keyword, status, pageNo, pageSize));
    }

    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> detail(@PathVariable Long id) {
        return R.ok((Object)this.communityService.getActivityDetail(id));
    }

    @PostMapping(value={"/create"})
    @RateLimiter(name="communityArticleCreateLimiter")
    public R<?> create(@Valid @RequestBody ActivityCreateDTO dto) {
        String userId = LoginHelper.getUserId().toString();
        return R.ok((Object)this.communityService.createActivity(dto, userId));
    }

    @PostMapping(value={"/register"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> register(@Valid @RequestBody ActivityRegistrationDTO dto) {
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        return R.ok((Object)this.communityService.registerActivity(dto, userId, userName, null));
    }

    @Generated
    public CommunityActivityController(CommunityService communityService, CommunityIdempotentService idempotentService) {
        this.communityService = communityService;
        this.idempotentService = idempotentService;
    }
}

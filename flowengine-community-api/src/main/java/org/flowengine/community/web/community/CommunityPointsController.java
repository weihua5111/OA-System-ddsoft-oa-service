/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.satoken.utils.LoginHelper
 *  org.flowengine.common.core.domain.R
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.community;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.community.dto.PointsAccountVO;
import org.flowengine.community.application.community.service.PointsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckLogin;

@RestController(value="flowengineCommunityPointsController")
@RequestMapping(value={"/fe/community-c/points"})
@SaCheckLogin
public class CommunityPointsController {
    private final PointsService pointsService;

    @GetMapping(value={"/account"})
    @RateLimiter(name="communityCommonLimiter")
    public R<PointsAccountVO> account() {
        Long userId = LoginHelper.getUserId();
        return R.ok(this.pointsService.getAccount(userId));
    }

    @GetMapping(value={"/records"})
    @RateLimiter(name="communityCommonLimiter")
    public R<Map<String, Object>> records(@RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        Long userId = LoginHelper.getUserId();
        return R.ok(this.pointsService.pageRecords(userId, pageNo, pageSize));
    }

    @Generated
    public CommunityPointsController(PointsService pointsService) {
        this.pointsService = pointsService;
    }
}

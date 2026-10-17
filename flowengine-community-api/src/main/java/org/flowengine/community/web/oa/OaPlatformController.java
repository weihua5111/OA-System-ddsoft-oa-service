/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.hutool.core.bean.BeanUtil
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.domain.service.oa.OaPlatformDomainService
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.web.bind.annotation.DeleteMapping
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.PutMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.oa;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.oa.dto.PlatformCreateDTO;
import org.flowengine.community.application.oa.dto.PlatformDetailCreateDTO;
import org.flowengine.community.domain.service.oa.OaPlatformDomainService;
import org.flowengine.common.security.SecurityContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckPermission;

@RestController
@RequestMapping(value={"/fe/oa-c/platform"})
public class OaPlatformController {
    private static final Logger log = LoggerFactory.getLogger(OaPlatformController.class);
    private final OaPlatformDomainService platformService;

    @SaCheckPermission(value = {"oa:platform:list"})
    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:service")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) Integer status, @RequestParam(required=false) String type, @RequestParam(required=false) String level, @RequestParam(required=false) String deployMode, @RequestParam(required=false) String categoryId, @RequestParam(required=false) String ownerDeptId, @RequestParam(required=false) Integer isRecommend, @RequestParam(required=false) Integer isHot, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        IPage page = this.platformService.findPlatformPage(keyword, status, type, level, deployMode, categoryId, ownerDeptId, isRecommend, isHot, pageNo, pageSize);
        log.info("[Performance] PlatformList API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)page);
    }

    @SaCheckPermission(value = {"oa:platform:query"})
    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> detail(@PathVariable String id) {
        long start = System.currentTimeMillis();
        Map result = this.platformService.findPlatformDetailWithContent(id);
        log.info("[Performance] PlatformDetail API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return result != null ? R.ok((Object)result) : R.fail((String)"\u5e73\u53f0\u4e0d\u5b58\u5728");
    }

    @SaCheckPermission(value = {"oa:platform:add"})
    @PostMapping(value={"/create"})
    @RateLimiter(name="rate:oa:service")
    public R<?> create(@RequestBody PlatformCreateDTO dto) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)dto, (String[])new String[0]));
        String id = this.platformService.createPlatform(data, this.getCurrentUserId());
        log.info("[Performance] PlatformCreate API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:platform:edit"})
    @PutMapping(value={"/update/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> update(@PathVariable String id, @RequestBody PlatformCreateDTO dto) {
        long start = System.currentTimeMillis();
        Map<String, Object> data = BeanUtil.beanToMap((Object)dto, (String[])new String[0]);
        data.put("id", Long.parseLong(id));
        this.platformService.updatePlatform(data, this.getCurrentUserId());
        log.info("[Performance] PlatformUpdate API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:platform:remove"})
    @DeleteMapping(value={"/delete/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> delete(@PathVariable String id) {
        this.platformService.deletePlatform(id, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:platform:status"})
    @PutMapping(value={"/status/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> updateStatus(@PathVariable String id, @RequestParam Integer status) {
        this.platformService.updatePlatformStatus(id, status);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:platform:list"})
    @GetMapping(value={"/recommend"})
    @RateLimiter(name="rate:oa:service")
    public R<?> recommend(@RequestParam(required=false, defaultValue="10") int limit) {
        List list = this.platformService.findRecommendPlatforms(limit);
        return R.ok((Object)list);
    }

    @SaCheckPermission(value = {"oa:platform:list"})
    @GetMapping(value={"/hot"})
    @RateLimiter(name="rate:oa:service")
    public R<?> hot(@RequestParam(required=false, defaultValue="10") int limit) {
        List list = this.platformService.findHotPlatforms(limit);
        return R.ok((Object)list);
    }

    @SaCheckPermission(value = {"oa:platform:query"})
    @GetMapping(value={"/stat"})
    @RateLimiter(name="rate:oa:service")
    public R<?> stat(@RequestParam(required=false) String categoryId, @RequestParam(required=false) String ownerDeptId) {
        Map stat = this.platformService.getPlatformStat(categoryId, ownerDeptId);
        return R.ok((Object)stat);
    }

    @SaCheckPermission(value = {"oa:platform:view"})
    @PostMapping(value={"/view/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> view(@PathVariable String id) {
        this.platformService.incrementViewCount(id);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:platform:use"})
    @PostMapping(value={"/use/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> use(@PathVariable String id) {
        this.platformService.incrementUseCount(id);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:platform:online"})
    @PutMapping(value={"/online/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> online(@PathVariable String id, @RequestParam Integer onlineCount) {
        this.platformService.updateOnlineCount(id, onlineCount);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:platform:downtime"})
    @PostMapping(value={"/downtime/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> downtime(@PathVariable String id) {
        this.platformService.recordDowntime(id);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:platform:detailAdd"})
    @PostMapping(value={"/detail/create"})
    @RateLimiter(name="rate:oa:service")
    public R<?> detailCreate(@RequestBody PlatformDetailCreateDTO dto) {
        HashMap<String, Object> data = new HashMap<String, Object>();
        data.put("platformId", dto.getPlatformId());
        data.put("detailType", dto.getDetailType());
        data.put("title", dto.getTitle());
        data.put("content", dto.getContent());
        data.put("sort", dto.getSort());
        String id = this.platformService.addPlatformDetail(data, this.getCurrentUserId());
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:platform:detailEdit"})
    @PutMapping(value={"/detail/update/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> detailUpdate(@PathVariable String id, @RequestBody PlatformDetailCreateDTO dto) {
        HashMap<String, Object> data = new HashMap<String, Object>();
        data.put("id", Long.parseLong(id));
        data.put("detailType", dto.getDetailType());
        data.put("title", dto.getTitle());
        data.put("content", dto.getContent());
        data.put("sort", dto.getSort());
        this.platformService.updatePlatformDetail(data, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:platform:detailRemove"})
    @DeleteMapping(value={"/detail/delete/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> detailDelete(@PathVariable String id) {
        this.platformService.deletePlatformDetail(id);
        return R.ok();
    }

    private String getCurrentUserId() {
        // 20261016-chenweihua-安全加固：原实现把操作人固定为 "1"（租户管理员 userId），
        // 叠加 /fe/oa-c/** 的匿名放行，匿名请求能以管理员身份改平台详情，且所有留痕都记成 1 号用户。
        // 改为取真实登录人，取不到即抛 NotLoginException（401）：
        // 「取不到登录人」不等于「用管理员继续」。
        Long userId = SecurityContext.getCurrentUserIdOrNull();
        if (userId == null) {
            throw NotLoginException.newInstance(StpUtil.getLoginType(),
                "not-login", "未登录或登录状态已失效", null);
        }
        return userId.toString();
    }

    public R<?> rateLimitFallback(Throwable t) {
        log.warn("Platform API rate limit triggered: {}", (Object)t.getMessage());
        return R.fail((int)429, (String)"\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    public R<?> circuitBreakerFallback(Throwable t) {
        log.error("Platform API circuit breaker triggered: {}", (Object)t.getMessage());
        return R.fail((int)503, (String)"\u670d\u52a1\u6682\u65f6\u4e0d\u53ef\u7528\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    @Generated
    public OaPlatformController(OaPlatformDomainService platformService) {
        this.platformService = platformService;
    }
}

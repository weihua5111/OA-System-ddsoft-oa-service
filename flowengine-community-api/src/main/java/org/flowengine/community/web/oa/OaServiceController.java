/*
 * Decompiled with CFR 0.152.
 *
 * Could not load the following classes:
 *  cn.hutool.core.bean.BeanUtil
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.domain.service.oa.OaServiceCategoryDomainService
 *  org.flowengine.community.domain.service.oa.OaServiceDomainService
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
import org.flowengine.common.security.SecurityContext;
import org.flowengine.community.application.oa.dto.ServiceCategoryCreateDTO;
import org.flowengine.community.application.oa.dto.ServiceCreateDTO;
import org.flowengine.community.application.oa.dto.ServiceDetailCreateDTO;
import org.flowengine.community.domain.service.oa.OaServiceCategoryDomainService;
import org.flowengine.community.domain.service.oa.OaServiceDomainService;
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
@RequestMapping(value={"/fe/oa-c/service"})
public class OaServiceController {
    private static final Logger log = LoggerFactory.getLogger(OaServiceController.class);
    private final OaServiceDomainService serviceService;
    private final OaServiceCategoryDomainService categoryService;

    @SaCheckPermission(value = {"oa:service:categoryList"})
    @GetMapping(value={"/category/list"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryList(@RequestParam(required=false) String keyword, @RequestParam(required=false) Integer status, @RequestParam(required=false) String parentId, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        IPage page = OaPageCompat.toMpPage(this.categoryService.findCategoryPage(keyword, status, parentId, pageNo, pageSize));
        log.info("[Performance] ServiceCategoryList API, cost={}ms, total={}", (Object)(System.currentTimeMillis() - start), (Object)page.getTotal());
        return R.ok((Object)page);
    }

    @SaCheckPermission(value = {"oa:service:categoryQuery"})
    @GetMapping(value={"/category/tree"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryTree() {
        List tree = this.categoryService.findCategoryTree();
        return R.ok((Object)tree);
    }

    @SaCheckPermission(value = {"oa:service:categoryQuery"})
    @GetMapping(value={"/category/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryDetail(@PathVariable String id) {
        Object category = this.categoryService.findCategoryById(id);
        return category != null ? R.ok((Object)category) : R.fail((String)"\u5206\u7c7b\u4e0d\u5b58\u5728");
    }

    @SaCheckPermission(value = {"oa:service:categoryAdd"})
    @PostMapping(value={"/category/create"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryCreate(@RequestBody ServiceCategoryCreateDTO dto) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)dto, (String[])new String[0]));
        String id = this.categoryService.createCategory(data, this.getCurrentUserId());
        log.info("[Performance] CategoryCreate API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:service:categoryEdit"})
    @PutMapping(value={"/category/update/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryUpdate(@PathVariable String id, @RequestBody ServiceCategoryCreateDTO dto) {
        long start = System.currentTimeMillis();
        Map<String, Object> data = BeanUtil.beanToMap((Object)dto, (String[])new String[0]);
        data.put("id", Long.parseLong(id));
        this.categoryService.updateCategory(data, this.getCurrentUserId());
        log.info("[Performance] CategoryUpdate API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:service:categoryRemove"})
    @DeleteMapping(value={"/category/delete/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryDelete(@PathVariable String id) {
        this.categoryService.deleteCategory(id, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:service:categoryStatus"})
    @PutMapping(value={"/category/status/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryUpdateStatus(@PathVariable String id, @RequestParam Integer status) {
        this.categoryService.updateCategoryStatus(id, String.valueOf(status));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:service:categoryQuery"})
    @GetMapping(value={"/category/stat"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryStat() {
        Map stat = this.categoryService.getCategoryStat();
        return R.ok((Object)stat);
    }

    @SaCheckPermission(value = {"oa:service:list"})
    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:service")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) Integer status, @RequestParam(required=false) String type, @RequestParam(required=false) String level, @RequestParam(required=false) String categoryId, @RequestParam(required=false) Integer isRecommend, @RequestParam(required=false) Integer isHot, @RequestParam(required=false) Integer isNew, @RequestParam(required=false) Integer isFree, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        IPage page = OaPageCompat.toMpPage(this.serviceService.findServicePage(keyword, status, type, level, categoryId, isRecommend, isHot, isNew, isFree, pageNo, pageSize));
        log.info("[Performance] ServiceList API, cost={}ms, total={}", (Object)(System.currentTimeMillis() - start), (Object)page.getTotal());
        return R.ok((Object)page);
    }

    @SaCheckPermission(value = {"oa:service:query"})
    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> detail(@PathVariable String id) {
        long start = System.currentTimeMillis();
        Map result = this.serviceService.findServiceDetailWithContent(id);
        log.info("[Performance] ServiceDetail API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return result != null ? R.ok((Object)result) : R.fail((String)"\u670d\u52a1\u4e0d\u5b58\u5728");
    }

    @SaCheckPermission(value = {"oa:service:add"})
    @PostMapping(value={"/create"})
    @RateLimiter(name="rate:oa:service")
    public R<?> create(@RequestBody ServiceCreateDTO dto) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)dto, (String[])new String[0]));
        String id = this.serviceService.createService(data, this.getCurrentUserId());
        log.info("[Performance] ServiceCreate API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:service:edit"})
    @PutMapping(value={"/update/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> update(@PathVariable String id, @RequestBody ServiceCreateDTO dto) {
        long start = System.currentTimeMillis();
        Map<String, Object> data = BeanUtil.beanToMap((Object)dto, (String[])new String[0]);
        data.put("id", Long.parseLong(id));
        this.serviceService.updateService(data, this.getCurrentUserId());
        log.info("[Performance] ServiceUpdate API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:service:remove"})
    @DeleteMapping(value={"/delete/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> delete(@PathVariable String id) {
        this.serviceService.deleteService(id, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:service:status"})
    @PutMapping(value={"/status/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> updateStatus(@PathVariable String id, @RequestParam Integer status) {
        this.serviceService.updateServiceStatus(id, status);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:service:list"})
    @GetMapping(value={"/recommend"})
    @RateLimiter(name="rate:oa:service")
    public R<?> recommend(@RequestParam(required=false, defaultValue="10") int limit) {
        List list = this.serviceService.findRecommendServices(limit);
        return R.ok((Object)list);
    }

    @SaCheckPermission(value = {"oa:service:list"})
    @GetMapping(value={"/hot"})
    @RateLimiter(name="rate:oa:service")
    public R<?> hot(@RequestParam(required=false, defaultValue="10") int limit) {
        List list = this.serviceService.findHotServices(limit);
        return R.ok((Object)list);
    }

    @SaCheckPermission(value = {"oa:service:list"})
    @GetMapping(value={"/new"})
    @RateLimiter(name="rate:oa:service")
    public R<?> newest(@RequestParam(required=false, defaultValue="10") int limit) {
        List list = this.serviceService.findNewServices(limit);
        return R.ok((Object)list);
    }

    @SaCheckPermission(value = {"oa:service:query"})
    @GetMapping(value={"/stat"})
    @RateLimiter(name="rate:oa:service")
    public R<?> stat(@RequestParam(required=false) String categoryId) {
        Map stat = this.serviceService.getServiceStat(categoryId);
        return R.ok((Object)stat);
    }

    @SaCheckPermission(value = {"oa:service:view"})
    @PostMapping(value={"/view/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> view(@PathVariable String id) {
        this.serviceService.incrementViewCount(id);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:service:detailAdd"})
    @PostMapping(value={"/detail/create"})
    @RateLimiter(name="rate:oa:service")
    public R<?> detailCreate(@RequestBody ServiceDetailCreateDTO dto) {
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)dto, (String[])new String[0]));
        String id = this.serviceService.addServiceDetail(data, this.getCurrentUserId());
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:service:detailEdit"})
    @PutMapping(value={"/detail/update/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> detailUpdate(@PathVariable String id, @RequestBody ServiceDetailCreateDTO dto) {
        Map<String, Object> data = BeanUtil.beanToMap((Object)dto, (String[])new String[0]);
        data.put("id", Long.parseLong(id));
        this.serviceService.updateServiceDetail(data, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:service:detailRemove"})
    @DeleteMapping(value={"/detail/delete/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> detailDelete(@PathVariable String id) {
        this.serviceService.deleteServiceDetail(id);
        return R.ok();
    }

    private String getCurrentUserId() {
        // 原实现把操作人固定为 "1"（租户管理员 userId），
        // 叠加 /fe/oa-c/** 的匿名放行，匿名请求能以管理员身份改服务详情，且留痕全部记成 1 号用户。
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
        log.warn("Service API rate limit triggered: {}", (Object)t.getMessage());
        return R.fail((int)429, (String)"\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    public R<?> circuitBreakerFallback(Throwable t) {
        log.error("Service API circuit breaker triggered: {}", (Object)t.getMessage());
        return R.fail((int)503, (String)"\u670d\u52a1\u6682\u65f6\u4e0d\u53ef\u7528\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    @Generated
    public OaServiceController(OaServiceDomainService serviceService, OaServiceCategoryDomainService categoryService) {
        this.serviceService = serviceService;
        this.categoryService = categoryService;
    }
}

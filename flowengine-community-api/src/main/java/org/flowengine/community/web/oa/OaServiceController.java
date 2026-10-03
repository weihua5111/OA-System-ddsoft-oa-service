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
import lombok.Generated;
import org.flowengine.common.core.domain.R;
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
import org.springframework.validation.annotation.Validated;

@RestController
@RequestMapping(value={"/fe/oa-c/service"})
public class OaServiceController {
    private static final Logger log = LoggerFactory.getLogger(OaServiceController.class);
    private final OaServiceDomainService serviceService;
    private final OaServiceCategoryDomainService categoryService;

    @GetMapping(value={"/category/list"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryList(@RequestParam(required=false) String keyword, @RequestParam(required=false) Integer status, @RequestParam(required=false) String parentId, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        IPage page = this.categoryService.findCategoryPage(keyword, status, parentId, pageNo, pageSize);
        log.info("[Performance] ServiceCategoryList API, cost={}ms, total={}", (Object)(System.currentTimeMillis() - start), (Object)page.getTotal());
        return R.ok((Object)page);
    }

    @GetMapping(value={"/category/tree"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryTree() {
        List tree = this.categoryService.findCategoryTree();
        return R.ok((Object)tree);
    }

    @GetMapping(value={"/category/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryDetail(@PathVariable String id) {
        Object category = this.categoryService.findCategoryById(id);
        return category != null ? R.ok((Object)category) : R.fail((String)"\u5206\u7c7b\u4e0d\u5b58\u5728");
    }

    @PostMapping(value={"/category/create"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryCreate(@Validated @RequestBody ServiceCategoryCreateDTO dto) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)dto, (String[])new String[0]));
        String id = this.categoryService.createCategory(data, this.getCurrentUserId());
        log.info("[Performance] CategoryCreate API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @PutMapping(value={"/category/update/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryUpdate(@PathVariable String id, @Validated @RequestBody ServiceCategoryCreateDTO dto) {
        long start = System.currentTimeMillis();
        Map<String, Object> data = BeanUtil.beanToMap((Object)dto, (String[])new String[0]);
        data.put("id", Long.parseLong(id));
        this.categoryService.updateCategory(data, this.getCurrentUserId());
        log.info("[Performance] CategoryUpdate API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @DeleteMapping(value={"/category/delete/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryDelete(@PathVariable String id) {
        this.categoryService.deleteCategory(id, this.getCurrentUserId());
        return R.ok();
    }

    @PutMapping(value={"/category/status/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryUpdateStatus(@PathVariable String id, @RequestParam Integer status) {
        this.categoryService.updateCategoryStatus(id, String.valueOf(status));
        return R.ok();
    }

    @GetMapping(value={"/category/stat"})
    @RateLimiter(name="rate:oa:service")
    public R<?> categoryStat() {
        Map stat = this.categoryService.getCategoryStat();
        return R.ok((Object)stat);
    }

    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:service")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) Integer status, @RequestParam(required=false) String type, @RequestParam(required=false) String level, @RequestParam(required=false) String categoryId, @RequestParam(required=false) Integer isRecommend, @RequestParam(required=false) Integer isHot, @RequestParam(required=false) Integer isNew, @RequestParam(required=false) Integer isFree, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        IPage page = this.serviceService.findServicePage(keyword, status, type, level, categoryId, isRecommend, isHot, isNew, isFree, pageNo, pageSize);
        log.info("[Performance] ServiceList API, cost={}ms, total={}", (Object)(System.currentTimeMillis() - start), (Object)page.getTotal());
        return R.ok((Object)page);
    }

    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> detail(@PathVariable String id) {
        long start = System.currentTimeMillis();
        Map result = this.serviceService.findServiceDetailWithContent(id);
        log.info("[Performance] ServiceDetail API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return result != null ? R.ok((Object)result) : R.fail((String)"\u670d\u52a1\u4e0d\u5b58\u5728");
    }

    @PostMapping(value={"/create"})
    @RateLimiter(name="rate:oa:service")
    public R<?> create(@Validated @RequestBody ServiceCreateDTO dto) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)dto, (String[])new String[0]));
        String id = this.serviceService.createService(data, this.getCurrentUserId());
        log.info("[Performance] ServiceCreate API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @PutMapping(value={"/update/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> update(@PathVariable String id, @Validated @RequestBody ServiceCreateDTO dto) {
        long start = System.currentTimeMillis();
        Map<String, Object> data = BeanUtil.beanToMap((Object)dto, (String[])new String[0]);
        data.put("id", Long.parseLong(id));
        this.serviceService.updateService(data, this.getCurrentUserId());
        log.info("[Performance] ServiceUpdate API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @DeleteMapping(value={"/delete/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> delete(@PathVariable String id) {
        this.serviceService.deleteService(id, this.getCurrentUserId());
        return R.ok();
    }

    @PutMapping(value={"/status/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> updateStatus(@PathVariable String id, @RequestParam Integer status) {
        this.serviceService.updateServiceStatus(id, status);
        return R.ok();
    }

    @GetMapping(value={"/recommend"})
    @RateLimiter(name="rate:oa:service")
    public R<?> recommend(@RequestParam(required=false, defaultValue="10") int limit) {
        List list = this.serviceService.findRecommendServices(limit);
        return R.ok((Object)list);
    }

    @GetMapping(value={"/hot"})
    @RateLimiter(name="rate:oa:service")
    public R<?> hot(@RequestParam(required=false, defaultValue="10") int limit) {
        List list = this.serviceService.findHotServices(limit);
        return R.ok((Object)list);
    }

    @GetMapping(value={"/new"})
    @RateLimiter(name="rate:oa:service")
    public R<?> newest(@RequestParam(required=false, defaultValue="10") int limit) {
        List list = this.serviceService.findNewServices(limit);
        return R.ok((Object)list);
    }

    @GetMapping(value={"/stat"})
    @RateLimiter(name="rate:oa:service")
    public R<?> stat(@RequestParam(required=false) String categoryId) {
        Map stat = this.serviceService.getServiceStat(categoryId);
        return R.ok((Object)stat);
    }

    @PostMapping(value={"/view/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> view(@PathVariable String id) {
        this.serviceService.incrementViewCount(id);
        return R.ok();
    }

    @PostMapping(value={"/detail/create"})
    @RateLimiter(name="rate:oa:service")
    public R<?> detailCreate(@RequestBody ServiceDetailCreateDTO dto) {
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)dto, (String[])new String[0]));
        String id = this.serviceService.addServiceDetail(data, this.getCurrentUserId());
        return R.ok((Object)id);
    }

    @PutMapping(value={"/detail/update/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> detailUpdate(@PathVariable String id, @RequestBody ServiceDetailCreateDTO dto) {
        Map<String, Object> data = BeanUtil.beanToMap((Object)dto, (String[])new String[0]);
        data.put("id", Long.parseLong(id));
        this.serviceService.updateServiceDetail(data, this.getCurrentUserId());
        return R.ok();
    }

    @DeleteMapping(value={"/detail/delete/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> detailDelete(@PathVariable String id) {
        this.serviceService.deleteServiceDetail(id);
        return R.ok();
    }

    private String getCurrentUserId() {
        return "1";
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

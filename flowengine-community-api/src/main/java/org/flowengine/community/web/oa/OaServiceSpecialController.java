/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.hutool.core.bean.BeanUtil
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.domain.service.oa.OaServiceSpecialDomainService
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
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.oa.dto.ServiceSpecialCreateDTO;
import org.flowengine.community.application.oa.dto.ServiceSpecialQueryDTO;
import org.flowengine.community.domain.service.oa.OaServiceSpecialDomainService;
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
@RequestMapping(value={"/fe/oa-c/business/special/service"})
public class OaServiceSpecialController {
    private static final Logger log = LoggerFactory.getLogger(OaServiceSpecialController.class);
    private final OaServiceSpecialDomainService serviceSpecialService;

    @SaCheckPermission(value = {"oa:specialService:list"})
    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:service")
    public R<?> serviceSpecialList(ServiceSpecialQueryDTO query) {
        long start = System.currentTimeMillis();
        HashMap<String, Object> q = new HashMap<String, Object>();
        q.put("pageNo", 1);
        q.put("pageSize", 10);
        q.put("keyword", query.getKeyword());
        q.put("status", query.getStatus());
        IPage page = this.serviceSpecialService.findServiceSpecialPage(q);
        log.info("[Performance] ServiceSpecialList API, cost={}ms, total={}", (Object)(System.currentTimeMillis() - start), (Object)page.getTotal());
        return R.ok((Object)page);
    }

    @SaCheckPermission(value = {"oa:specialService:list"})
    @GetMapping(value={"/all"})
    @RateLimiter(name="rate:oa:service")
    public R<?> serviceSpecialAll(@RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        IPage page = this.serviceSpecialService.findAllServiceSpecialPage(pageNo, pageSize);
        return R.ok((Object)page);
    }

    @SaCheckPermission(value = {"oa:specialService:query"})
    @GetMapping(value={"/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> serviceSpecialDetail(@PathVariable Long id) {
        Object special = this.serviceSpecialService.findServiceSpecialById(String.valueOf(id));
        return special != null ? R.ok((Object)special) : R.fail((String)"\u4e13\u9898\u4e0d\u5b58\u5728");
    }

    @SaCheckPermission(value = {"oa:specialService:add"})
    @PostMapping
    @RateLimiter(name="rate:oa:service")
    public R<?> serviceSpecialCreate(@RequestBody ServiceSpecialCreateDTO dto) {
        try {
            HashMap data = new HashMap(BeanUtil.beanToMap((Object)dto, (String[])new String[0]));
            Long id = this.serviceSpecialService.createServiceSpecial(data, "system");
            return R.ok((Object)id);
        }
        catch (Exception e) {
            log.error("Failed to create service special", (Throwable)e);
            return R.fail((String)e.getMessage());
        }
    }

    @SaCheckPermission(value = {"oa:specialService:edit"})
    @PutMapping
    @RateLimiter(name="rate:oa:service")
    public R<?> serviceSpecialUpdate(@RequestBody ServiceSpecialCreateDTO dto) {
        try {
            HashMap data = new HashMap(BeanUtil.beanToMap((Object)dto, (String[])new String[0]));
            this.serviceSpecialService.updateServiceSpecial(data, "system");
            return R.ok();
        }
        catch (Exception e) {
            log.error("Failed to update service special", (Throwable)e);
            return R.fail((String)e.getMessage());
        }
    }

    @SaCheckPermission(value = {"oa:specialService:remove"})
    @DeleteMapping(value={"/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> serviceSpecialDelete(@PathVariable Long id) {
        try {
            this.serviceSpecialService.deleteServiceSpecial(String.valueOf(id), "system");
            return R.ok();
        }
        catch (Exception e) {
            log.error("Failed to delete service special", (Throwable)e);
            return R.fail((String)e.getMessage());
        }
    }

    @SaCheckPermission(value = {"oa:specialService:query"})
    @GetMapping(value={"/stat"})
    @RateLimiter(name="rate:oa:service")
    public R<?> serviceSpecialStat() {
        long count = this.serviceSpecialService.getServiceSpecialCount();
        return R.ok((Object)count);
    }

    @Generated
    public OaServiceSpecialController(OaServiceSpecialDomainService serviceSpecialService) {
        this.serviceSpecialService = serviceSpecialService;
    }
}

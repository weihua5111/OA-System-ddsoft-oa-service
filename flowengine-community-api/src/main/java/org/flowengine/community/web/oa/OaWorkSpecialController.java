/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.hutool.core.bean.BeanUtil
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.domain.service.oa.OaWorkSpecialDomainService
 *  org.flowengine.community.domain.vo.WorkSpecialVO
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
import org.flowengine.community.application.oa.dto.WorkSpecialCreateDTO;
import org.flowengine.community.application.oa.dto.WorkSpecialQueryDTO;
import org.flowengine.community.domain.service.oa.OaWorkSpecialDomainService;
import org.flowengine.community.domain.vo.WorkSpecialVO;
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
@RequestMapping(value={"/fe/oa-c/business/special/work"})
public class OaWorkSpecialController {
    private static final Logger log = LoggerFactory.getLogger(OaWorkSpecialController.class);
    private final OaWorkSpecialDomainService workSpecialService;

    @SaCheckPermission(value = {"oa:specialWork:list"})
    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:service")
    public R<?> workSpecialList(WorkSpecialQueryDTO query) {
        long start = System.currentTimeMillis();
        HashMap<String, Object> q = new HashMap<String, Object>();
        q.put("pageNo", 1);
        q.put("pageSize", 10);
        q.put("keyword", query.getKeyword());
        q.put("status", query.getStatus());
        IPage page = this.workSpecialService.findWorkSpecialPage(q);
        log.info("[Performance] WorkSpecialList API, cost={}ms, total={}", (Object)(System.currentTimeMillis() - start), (Object)page.getTotal());
        return R.ok((Object)page);
    }

    @SaCheckPermission(value = {"oa:specialWork:list"})
    @GetMapping(value={"/all"})
    @RateLimiter(name="rate:oa:service")
    public R<?> workSpecialAll(@RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        IPage page = this.workSpecialService.findAllWorkSpecialPage(pageNo, pageSize);
        return R.ok((Object)page);
    }

    @SaCheckPermission(value = {"oa:specialWork:query"})
    @GetMapping(value={"/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> workSpecialDetail(@PathVariable Long id) {
        WorkSpecialVO special = this.workSpecialService.findWorkSpecialById(String.valueOf(id));
        return special != null ? R.ok((Object)special) : R.fail((String)"\u4e13\u9898\u4e0d\u5b58\u5728");
    }

    @SaCheckPermission(value = {"oa:specialWork:add"})
    @PostMapping
    @RateLimiter(name="rate:oa:service")
    public R<?> workSpecialCreate(@RequestBody WorkSpecialCreateDTO dto) {
        try {
            HashMap data = new HashMap(BeanUtil.beanToMap((Object)dto, (String[])new String[0]));
            String id = this.workSpecialService.createWorkSpecial(data, "system");
            return R.ok((Object)id);
        }
        catch (Exception e) {
            log.error("Failed to create work special", (Throwable)e);
            return R.fail((String)e.getMessage());
        }
    }

    @SaCheckPermission(value = {"oa:specialWork:edit"})
    @PutMapping
    @RateLimiter(name="rate:oa:service")
    public R<?> workSpecialUpdate(@RequestBody WorkSpecialCreateDTO dto) {
        try {
            HashMap data = new HashMap(BeanUtil.beanToMap((Object)dto, (String[])new String[0]));
            this.workSpecialService.updateWorkSpecial(data, "system");
            return R.ok();
        }
        catch (Exception e) {
            log.error("Failed to update work special", (Throwable)e);
            return R.fail((String)e.getMessage());
        }
    }

    @SaCheckPermission(value = {"oa:specialWork:remove"})
    @DeleteMapping(value={"/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> workSpecialDelete(@PathVariable Long id) {
        try {
            this.workSpecialService.deleteWorkSpecial(String.valueOf(id), "system");
            return R.ok();
        }
        catch (Exception e) {
            log.error("Failed to delete work special", (Throwable)e);
            return R.fail((String)e.getMessage());
        }
    }

    @SaCheckPermission(value = {"oa:specialWork:query"})
    @GetMapping(value={"/stat"})
    @RateLimiter(name="rate:oa:service")
    public R<?> workSpecialStat() {
        long count = this.workSpecialService.getWorkSpecialCount();
        return R.ok((Object)count);
    }

    @Generated
    public OaWorkSpecialController(OaWorkSpecialDomainService workSpecialService) {
        this.workSpecialService = workSpecialService;
    }
}

/*
 * Decompiled with CFR 0.152.
 *
 * Could not load the following classes:
 *  cn.hutool.core.bean.BeanUtil
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.domain.service.oa.OaFormTemplateDomainService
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
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.SecurityContext;
import org.flowengine.community.domain.service.oa.OaFormTemplateDomainService;
import org.flowengine.community.web.oa.po.OaFormTemplateCategoryPO;
import org.flowengine.community.web.oa.po.OaFormTemplatePO;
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
@RequestMapping(value={"/fe/oa-c/form/template"})
public class OaFormTemplateController {
    private static final Logger log = LoggerFactory.getLogger(OaFormTemplateController.class);
    private final OaFormTemplateDomainService templateService;

    @SaCheckPermission(value = {"oa:formTemplate:list"})
    @GetMapping(value={"/public/list"})
    @RateLimiter(name="rate:oa:default")
    public R<?> publicList(@RequestParam(required=false) String keyword, @RequestParam(required=false) String categoryId, @RequestParam(required=false) String templateType, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        IPage page = OaPageCompat.toMpPage(this.templateService.findPublicTemplatePage(keyword, categoryId, templateType, pageNo, pageSize));
        log.info("[Performance] PublicTemplateList API, keyword={}, cost={}ms", (Object)keyword, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)page);
    }

    @SaCheckPermission(value = {"oa:formTemplate:list"})
    @GetMapping(value={"/recommend/list"})
    @RateLimiter(name="rate:oa:default")
    public R<?> recommendList() {
        return R.ok((Object)this.templateService.findRecommendList());
    }

    @SaCheckPermission(value = {"oa:formTemplate:list"})
    @GetMapping(value={"/my/list"})
    @RateLimiter(name="rate:oa:default")
    public R<?> myList(@RequestParam(required=false) String keyword, @RequestParam(required=false) String templateType, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        IPage page = OaPageCompat.toMpPage(this.templateService.findMyTemplatePage(this.getCurrentUserId(), keyword, templateType, pageNo, pageSize));
        log.info("[Performance] MyTemplateList API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)page);
    }

    @SaCheckPermission(value = {"oa:formTemplate:query"})
    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> detail(@PathVariable String id) {
        return R.ok((Object)this.templateService.findTemplateDetail(id));
    }

    @SaCheckPermission(value = {"oa:formTemplate:add"})
    @PostMapping(value={"/create"})
    @RateLimiter(name="rate:oa:default")
    public R<?> create(@RequestBody OaFormTemplatePO template) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)template, (String[])new String[0]));
        String id = this.templateService.createTemplate(data, this.getCurrentUserId());
        log.info("[Performance] CreateTemplate API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:formTemplate:edit"})
    @PutMapping(value={"/update/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> update(@PathVariable String id, @RequestBody OaFormTemplatePO template) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)template, (String[])new String[0]));
        this.templateService.updateTemplate(id, data, this.getCurrentUserId());
        log.info("[Performance] UpdateTemplate API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:formTemplate:publish"})
    @PostMapping(value={"/publish/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> publish(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.templateService.publishTemplate(id, this.getCurrentUserId());
        log.info("[Performance] PublishTemplate API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:formTemplate:remove"})
    @DeleteMapping(value={"/delete/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> delete(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.templateService.deleteTemplate(id, this.getCurrentUserId());
        log.info("[Performance] DeleteTemplate API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:formTemplate:use"})
    @PostMapping(value={"/use/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> use(@PathVariable String id) {
        this.templateService.useTemplate(id);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:formTemplate:categoryList"})
    @GetMapping(value={"/category/list"})
    @RateLimiter(name="rate:oa:default")
    public R<?> categoryList() {
        return R.ok((Object)this.templateService.findCategoryList());
    }

    @SaCheckPermission(value = {"oa:formTemplate:categoryAdd"})
    @PostMapping(value={"/category/create"})
    @RateLimiter(name="rate:oa:default")
    public R<?> createCategory(@RequestBody OaFormTemplateCategoryPO category) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)category, (String[])new String[0]));
        String id = this.templateService.createCategory(data, this.getCurrentUserId());
        log.info("[Performance] CreateTemplateCategory API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:formTemplate:categoryEdit"})
    @PutMapping(value={"/category/update/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> updateCategory(@PathVariable String id, @RequestBody OaFormTemplateCategoryPO category) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)category, (String[])new String[0]));
        this.templateService.updateCategory(id, data, this.getCurrentUserId());
        log.info("[Performance] UpdateTemplateCategory API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:formTemplate:categoryRemove"})
    @DeleteMapping(value={"/category/delete/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> deleteCategory(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.templateService.deleteCategory(id, this.getCurrentUserId());
        log.info("[Performance] DeleteTemplateCategory API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    private String getCurrentUserId() {
        // 原实现把操作人固定为 "1"（租户管理员 userId），
        // 叠加 /fe/oa-c/** 的匿名放行，匿名请求能以管理员身份增删表单模板，且留痕全部记成 1 号用户。
        // 改为取真实登录人，取不到即抛 NotLoginException（401）：
        // 「取不到登录人」不等于「用管理员继续」。
        Long userId = SecurityContext.getCurrentUserIdOrNull();
        if (userId == null) {
            throw NotLoginException.newInstance(StpUtil.getLoginType(),
                "not-login", "未登录或登录状态已失效", null);
        }
        return userId.toString();
    }

    @Generated
    public OaFormTemplateController(OaFormTemplateDomainService templateService) {
        this.templateService = templateService;
    }
}

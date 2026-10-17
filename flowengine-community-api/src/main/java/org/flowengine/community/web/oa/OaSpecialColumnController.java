/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.common.security.SecurityContext
 *  org.flowengine.community.application.oa.dto.SpecialColumnDTO
 *  org.flowengine.community.domain.service.oa.OaSpecialColumnDomainService
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.web.bind.annotation.DeleteMapping
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.PutMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.oa;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import java.util.HashMap;
import java.util.List;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.SecurityContext;
import org.flowengine.community.application.oa.dto.SpecialColumnDTO;
import org.flowengine.community.domain.service.oa.OaSpecialColumnDomainService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckPermission;

@RestController
@RequestMapping(value={"/fe/oa-c/business/column"})
public class OaSpecialColumnController {
    private static final Logger log = LoggerFactory.getLogger(OaSpecialColumnController.class);
    private final OaSpecialColumnDomainService specialColumnService;

    @SaCheckPermission(value = {"oa:specialColumn:list"})
    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:service")
    public R<?> columnList() {
        List columns = this.specialColumnService.findAllColumns();
        return R.ok((Object)columns);
    }

    @SaCheckPermission(value = {"oa:specialColumn:list"})
    @GetMapping(value={"/enabled"})
    @RateLimiter(name="rate:oa:service")
    public R<?> columnEnabled() {
        List columns = this.specialColumnService.findEnabledColumns();
        return R.ok((Object)columns);
    }

    @SaCheckPermission(value = {"oa:specialColumn:query"})
    @GetMapping(value={"/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> columnDetail(@PathVariable Long id) {
        Object column = this.specialColumnService.findColumnById(String.valueOf(id));
        return column != null ? R.ok((Object)column) : R.fail((String)"\u680f\u76ee\u4e0d\u5b58\u5728");
    }

    @SaCheckPermission(value = {"oa:specialColumn:add"})
    @PostMapping
    @RateLimiter(name="rate:oa:service")
    public R<?> columnCreate(@RequestBody SpecialColumnDTO column) {
        try {
            HashMap<String, Object> data = new HashMap<String, Object>();
            data.put("columnName", column.columnName());
            data.put("columnCode", column.columnCode());
            data.put("classifyId", column.classifyId());
            data.put("coverUrl", column.coverUrl());
            data.put("description", column.description());
            data.put("sort", column.sort());
            data.put("status", column.status());
            String id = this.specialColumnService.createColumn(data, this.getCurrentUserId());
            return R.ok((Object)id);
        }
        catch (Exception e) {
            log.error("Failed to create column", (Throwable)e);
            return R.fail((String)e.getMessage());
        }
    }

    @SaCheckPermission(value = {"oa:specialColumn:edit"})
    @PutMapping
    @RateLimiter(name="rate:oa:service")
    public R<?> columnUpdate(@RequestBody SpecialColumnDTO column) {
        try {
            HashMap<String, Object> data = new HashMap<String, Object>();
            data.put("id", column.id());
            data.put("columnName", column.columnName());
            data.put("columnCode", column.columnCode());
            data.put("classifyId", column.classifyId());
            data.put("coverUrl", column.coverUrl());
            data.put("description", column.description());
            data.put("sort", column.sort());
            data.put("status", column.status());
            this.specialColumnService.updateColumn(String.valueOf(column.id()), data, this.getCurrentUserId());
            return R.ok();
        }
        catch (Exception e) {
            log.error("Failed to update column", (Throwable)e);
            return R.fail((String)e.getMessage());
        }
    }

    @SaCheckPermission(value = {"oa:specialColumn:remove"})
    @DeleteMapping(value={"/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> columnDelete(@PathVariable Long id) {
        try {
            this.specialColumnService.deleteColumn(id);
            return R.ok();
        }
        catch (Exception e) {
            log.error("Failed to delete column", (Throwable)e);
            return R.fail((String)e.getMessage());
        }
    }

    private String getCurrentUserId() {
        // 20261016-chenweihua-安全加固：原实现取不到登录人时兜底为 "1"（租户管理员），
        // 叠加 /fe/oa-c/** 的匿名放行，匿名请求能以管理员身份增删专栏，且留痕全部记成 1 号用户。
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
    public OaSpecialColumnController(OaSpecialColumnDomainService specialColumnService) {
        this.specialColumnService = specialColumnService;
    }
}

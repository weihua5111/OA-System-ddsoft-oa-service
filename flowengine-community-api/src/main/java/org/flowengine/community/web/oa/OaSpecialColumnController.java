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

@RestController
@RequestMapping(value={"/fe/oa-c/business/column"})
public class OaSpecialColumnController {
    private static final Logger log = LoggerFactory.getLogger(OaSpecialColumnController.class);
    private final OaSpecialColumnDomainService specialColumnService;

    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:service")
    public R<?> columnList() {
        List columns = this.specialColumnService.findAllColumns();
        return R.ok((Object)columns);
    }

    @GetMapping(value={"/enabled"})
    @RateLimiter(name="rate:oa:service")
    public R<?> columnEnabled() {
        List columns = this.specialColumnService.findEnabledColumns();
        return R.ok((Object)columns);
    }

    @GetMapping(value={"/{id}"})
    @RateLimiter(name="rate:oa:service")
    public R<?> columnDetail(@PathVariable Long id) {
        Object column = this.specialColumnService.findColumnById(String.valueOf(id));
        return column != null ? R.ok((Object)column) : R.fail((String)"\u680f\u76ee\u4e0d\u5b58\u5728");
    }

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
        Long userId = SecurityContext.getCurrentUserIdOrNull();
        return userId != null ? userId.toString() : "1";
    }

    @Generated
    public OaSpecialColumnController(OaSpecialColumnDomainService specialColumnService) {
        this.specialColumnService = specialColumnService;
    }
}

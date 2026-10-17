/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.domain.service.oa.OaProjectDomainService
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

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.SecurityContext;
import org.flowengine.community.domain.service.oa.OaProjectDomainService;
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

@RestController(value="flowengineCommunityOaProjectController")
@RequestMapping(value={"/fe/oa-c/project-ext"})
public class OaProjectController {
    private static final Logger log = LoggerFactory.getLogger(OaProjectController.class);
    private final OaProjectDomainService projectService;

    @SaCheckPermission(value = {"oa:projectExt:list"})
    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:project")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) String status, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        IPage page = this.projectService.findProjectPage(keyword, status, pageNo, pageSize);
        log.info("[Performance] ProjectList API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)page);
    }

    @SaCheckPermission(value = {"oa:projectExt:query"})
    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="rate:oa:project")
    public R<?> detail(@PathVariable String id) {
        return R.ok((Object)this.projectService.findProjectDetail(id));
    }

    @SaCheckPermission(value = {"oa:projectExt:stageList"})
    @GetMapping(value={"/stage/list/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    public R<?> stageList(@PathVariable String projectId) {
        return R.ok((Object)this.projectService.findProjectStageList(projectId));
    }

    @SaCheckPermission(value = {"oa:projectExt:milestoneList"})
    @GetMapping(value={"/milestone/list/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    public R<?> milestoneList(@PathVariable String projectId) {
        long start = System.currentTimeMillis();
        List list = this.projectService.findMilestoneList(projectId);
        log.info("[Performance] MilestoneList API, projectId={}, cost={}ms", (Object)projectId, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)list);
    }

    @SaCheckPermission(value = {"oa:projectExt:milestoneAdd"})
    @PostMapping(value={"/milestone/create"})
    @RateLimiter(name="rate:oa:project")
    public R<?> createMilestone(@RequestBody Map<String, Object> milestone) {
        long start = System.currentTimeMillis();
        String id = this.projectService.createMilestone(milestone, this.getCurrentUserId());
        log.info("[Performance] CreateMilestone API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:projectExt:milestoneEdit"})
    @PutMapping(value={"/milestone/update/{id}"})
    @RateLimiter(name="rate:oa:project")
    public R<?> updateMilestone(@PathVariable String id, @RequestBody Map<String, Object> milestone) {
        long start = System.currentTimeMillis();
        milestone.put("id", id);
        this.projectService.updateMilestone(id, milestone, this.getCurrentUserId());
        log.info("[Performance] UpdateMilestone API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:projectExt:milestoneRemove"})
    @DeleteMapping(value={"/milestone/delete/{id}"})
    @RateLimiter(name="rate:oa:project")
    public R<?> deleteMilestone(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.projectService.deleteMilestone(id, this.getCurrentUserId());
        log.info("[Performance] DeleteMilestone API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:projectExt:milestoneComplete"})
    @PostMapping(value={"/milestone/complete/{id}"})
    @RateLimiter(name="rate:oa:project")
    public R<?> completeMilestone(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.projectService.completeMilestone(id, this.getCurrentUserId());
        log.info("[Performance] CompleteMilestone API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:projectExt:query"})
    @GetMapping(value={"/kanban/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    public R<?> kanban(@PathVariable String projectId) {
        long start = System.currentTimeMillis();
        Map kanban = this.projectService.getKanbanData(projectId);
        log.info("[Performance] Kanban API, projectId={}, cost={}ms", (Object)projectId, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)kanban);
    }

    @SaCheckPermission(value = {"oa:projectExt:reportQuery"})
    @GetMapping(value={"/report"})
    @RateLimiter(name="rate:oa:project")
    public R<?> report(@RequestParam(required=false) String projectId, @RequestParam(required=false) String startDate, @RequestParam(required=false) String endDate) {
        long start = System.currentTimeMillis();
        Map report = this.projectService.getProjectReport(projectId, startDate, endDate);
        log.info("[Performance] ProjectReport API, projectId={}, cost={}ms", (Object)projectId, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)report);
    }

    @RateLimiter(name="rate:oa:project")
    public R<?> rateLimitFallback(Throwable t) {
        return R.fail((int)429, (String)"\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41");
    }

    private String getCurrentUserId() {
        // 20261016-chenweihua-安全加固：原实现把操作人固定为 "1"（租户管理员 userId），
        // 叠加 /fe/oa-c/** 的匿名放行，匿名请求能以管理员身份读写项目数据，且留痕全部记成 1 号用户。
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
    public OaProjectController(OaProjectDomainService projectService) {
        this.projectService = projectService;
    }
}

/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.dev33.satoken.stp.StpUtil
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  io.swagger.v3.oas.annotations.Operation
 *  io.swagger.v3.oas.annotations.Parameter
 *  io.swagger.v3.oas.annotations.tags.Tag
 *  jakarta.validation.Valid
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.application.oa.dto.CommentCreateDTO
 *  org.flowengine.community.infrastructure.oa.persistence.FeOaProjectPO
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

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.oa.dto.CalendarEventDTO;
import org.flowengine.community.application.oa.dto.CommentCreateDTO;
import org.flowengine.community.application.oa.dto.CommentDTO;
import org.flowengine.community.application.oa.dto.GanttTaskDTO;
import org.flowengine.community.application.oa.dto.MemberDTO;
import org.flowengine.community.application.oa.dto.ProjectCreateDTO;
import org.flowengine.community.application.oa.dto.ProjectDetailDTO;
import org.flowengine.community.application.oa.dto.ProjectQueryDTO;
import org.flowengine.community.application.oa.dto.ProjectStatisticsDTO;
import org.flowengine.community.application.oa.dto.StageDTO;
import org.flowengine.community.application.oa.service.ProjectService;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectPO;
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

@RestController(value="communityProjectController")
@RequestMapping(value={"/fe/oa-c/project"})
@Tag(name="OA\u9879\u76ee\u7ba1\u7406", description="\u9879\u76ee\u7ba1\u7406\u76f8\u5173\u63a5\u53e3")
public class ProjectController {
    private static final Logger log = LoggerFactory.getLogger(ProjectController.class);
    private final ProjectService projectService;

    @SaCheckPermission(value = {"oa:project:list"})
    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u67e5\u8be2\u9879\u76ee\u5217\u8868", description="\u5206\u9875\u67e5\u8be2\u9879\u76ee\u7ba1\u7406\u5217\u8868")
    public R<?> list(@Parameter(description="\u5173\u952e\u8bcd\u641c\u7d22") @RequestParam(required=false) String keyword, @Parameter(description="\u9879\u76ee\u72b6\u6001") @RequestParam(required=false) String status, @Parameter(description="\u8d1f\u8d23\u4ebaID") @RequestParam(required=false) String leaderId, @Parameter(description="\u9875\u7801") @RequestParam(defaultValue="1") int pageNo, @Parameter(description="\u6bcf\u9875\u5927\u5c0f") @RequestParam(defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        ProjectQueryDTO query = new ProjectQueryDTO(keyword, status, null, leaderId, null, null, pageNo, pageSize);
        IPage<FeOaProjectPO> page = this.projectService.findProjectPage(query);
        log.info("[Performance] ProjectList API, keyword={}, cost={}ms", (Object)keyword, (Object)(System.currentTimeMillis() - start));
        return R.ok(page);
    }

    @SaCheckPermission(value = {"oa:project:query"})
    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u67e5\u8be2\u9879\u76ee\u8be6\u60c5", description="\u6839\u636eID\u67e5\u8be2\u9879\u76ee\u8be6\u60c5\uff0c\u5305\u542b\u6210\u5458\u3001\u9636\u6bb5\u7b49\u4fe1\u606f")
    public R<?> detail(@PathVariable String id) {
        long start = System.currentTimeMillis();
        String userId = this.getCurrentUserId();
        ProjectDetailDTO detail = this.projectService.findProjectDetail(id, userId);
        log.info("[Performance] ProjectDetail API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)detail);
    }

    @SaCheckPermission(value = {"oa:project:add"})
    @PostMapping(value={"/create"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u521b\u5efa\u9879\u76ee", description="\u521b\u5efa\u65b0\u9879\u76ee")
    public R<?> create(@Valid @RequestBody ProjectCreateDTO dto) {
        long start = System.currentTimeMillis();
        String userId = this.getCurrentUserId();
        String id = this.projectService.createProject(dto, userId);
        log.info("[Performance] ProjectCreate API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:project:edit"})
    @PutMapping(value={"/update/{id}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u66f4\u65b0\u9879\u76ee", description="\u66f4\u65b0\u9879\u76ee\u4fe1\u606f")
    public R<?> update(@PathVariable String id, @Valid @RequestBody ProjectCreateDTO dto) {
        long start = System.currentTimeMillis();
        String userId = this.getCurrentUserId();
        this.projectService.updateProject(id, dto, userId);
        log.info("[Performance] ProjectUpdate API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:project:remove"})
    @DeleteMapping(value={"/delete/{id}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u5220\u9664\u9879\u76ee", description="\u5220\u9664\u9879\u76ee\uff08\u903b\u8f91\u5220\u9664\uff09")
    public R<?> delete(@PathVariable String id) {
        long start = System.currentTimeMillis();
        String userId = this.getCurrentUserId();
        this.projectService.deleteProject(id, userId);
        log.info("[Performance] ProjectDelete API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:project:status"})
    @PutMapping(value={"/status/{id}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u66f4\u65b0\u9879\u76ee\u72b6\u6001", description="\u66f4\u65b0\u9879\u76ee\u72b6\u6001\uff1aplanning/inProgress/completed/suspended")
    public R<?> updateStatus(@PathVariable String id, @RequestParam String status) {
        long start = System.currentTimeMillis();
        String userId = this.getCurrentUserId();
        this.projectService.updateProjectStatus(id, status, userId);
        log.info("[Performance] ProjectStatusUpdate API, id={}, status={}, cost={}ms", new Object[]{id, status, System.currentTimeMillis() - start});
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:project:lock"})
    @PutMapping(value={"/lock/{id}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u51bb\u7ed3/\u89e3\u51bb\u9879\u76ee", description="\u51bb\u7ed3\u6216\u89e3\u51bb\u9879\u76ee")
    public R<?> updateLock(@PathVariable String id, @RequestParam boolean lock) {
        long start = System.currentTimeMillis();
        String userId = this.getCurrentUserId();
        this.projectService.updateProjectLock(id, lock, userId);
        log.info("[Performance] ProjectLock API, id={}, lock={}, cost={}ms", new Object[]{id, lock, System.currentTimeMillis() - start});
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:project:memberList"})
    @GetMapping(value={"/member/list/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u67e5\u8be2\u9879\u76ee\u6210\u5458", description="\u67e5\u8be2\u9879\u76ee\u6210\u5458\u5217\u8868")
    public R<?> memberList(@PathVariable String projectId) {
        List<MemberDTO> members = this.projectService.findProjectMembers(projectId);
        return R.ok(members);
    }

    @SaCheckPermission(value = {"oa:project:memberAdd"})
    @PostMapping(value={"/member/add/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u6dfb\u52a0\u9879\u76ee\u6210\u5458", description="\u6dfb\u52a0\u9879\u76ee\u6210\u5458")
    public R<?> addMember(@PathVariable String projectId, @Valid @RequestBody MemberDTO member) {
        String userId = this.getCurrentUserId();
        this.projectService.addMember(projectId, member, userId);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:project:memberRemove"})
    @DeleteMapping(value={"/member/remove/{id}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u79fb\u9664\u9879\u76ee\u6210\u5458", description="\u79fb\u9664\u9879\u76ee\u6210\u5458")
    public R<?> removeMember(@PathVariable String id) {
        String userId = this.getCurrentUserId();
        this.projectService.removeMember(id, userId);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:project:stageList"})
    @GetMapping(value={"/stage/list/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u67e5\u8be2\u9879\u76ee\u9636\u6bb5", description="\u67e5\u8be2\u9879\u76ee\u9636\u6bb5\u5217\u8868\uff08\u6811\u5f62\u7ed3\u6784\uff09")
    public R<?> stageList(@PathVariable String projectId) {
        List<StageDTO> stages = this.projectService.findProjectStages(projectId);
        return R.ok(stages);
    }

    @SaCheckPermission(value = {"oa:project:stageAdd"})
    @PostMapping(value={"/stage/create/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u521b\u5efa\u9636\u6bb5", description="\u5728\u9879\u76ee\u4e2d\u521b\u5efa\u9636\u6bb5")
    public R<?> createStage(@PathVariable String projectId, @Valid @RequestBody StageDTO stage) {
        String userId = this.getCurrentUserId();
        String stageId = this.projectService.createStage(projectId, stage, userId);
        return R.ok((Object)stageId);
    }

    @SaCheckPermission(value = {"oa:project:commentList"})
    @GetMapping(value={"/comment/list/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u67e5\u8be2\u9879\u76ee\u8bc4\u8bba", description="\u67e5\u8be2\u9879\u76ee\u8bc4\u8bba\u5217\u8868\uff08\u6811\u5f62\u7ed3\u6784\uff09")
    public R<?> commentList(@PathVariable String projectId) {
        List<CommentDTO> comments = this.projectService.findProjectComments(projectId);
        return R.ok(comments);
    }

    @SaCheckPermission(value = {"oa:project:commentAdd"})
    @PostMapping(value={"/comment/add/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u6dfb\u52a0\u8bc4\u8bba", description="\u6dfb\u52a0\u9879\u76ee\u8bc4\u8bba")
    public R<?> addComment(@PathVariable String projectId, @Valid @RequestBody CommentCreateDTO comment) {
        String userId = this.getCurrentUserId();
        String userName = this.getCurrentUserName();
        String userPhoto = this.getCurrentUserPhoto();
        String commentId = this.projectService.addComment(projectId, comment, userId, userName, userPhoto);
        return R.ok((Object)commentId);
    }

    @SaCheckPermission(value = {"oa:project:like"})
    @PostMapping(value={"/like/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u70b9\u8d5e\u9879\u76ee", description="\u5bf9\u9879\u76ee\u8fdb\u884c\u70b9\u8d5e")
    public R<?> likeProject(@PathVariable String projectId) {
        String userId = this.getCurrentUserId();
        String userName = this.getCurrentUserName();
        this.projectService.likeProject(projectId, userId, userName);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:project:unlike"})
    @DeleteMapping(value={"/like/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u53d6\u6d88\u70b9\u8d5e", description="\u53d6\u6d88\u9879\u76ee\u70b9\u8d5e")
    public R<?> unlikeProject(@PathVariable String projectId) {
        String userId = this.getCurrentUserId();
        this.projectService.unlikeProject(projectId, userId);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:project:query"})
    @GetMapping(value={"/kanban/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u83b7\u53d6\u770b\u677f\u6570\u636e", description="\u83b7\u53d6\u9879\u76ee\u770b\u677f\u89c6\u56fe\u6570\u636e")
    public R<?> kanban(@PathVariable String projectId) {
        long start = System.currentTimeMillis();
        Map<String, Object> kanban = this.projectService.getKanbanData(projectId);
        log.info("[Performance] Kanban API, projectId={}, cost={}ms", (Object)projectId, (Object)(System.currentTimeMillis() - start));
        return R.ok(kanban);
    }

    @SaCheckPermission(value = {"oa:project:query"})
    @GetMapping(value={"/gantt/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u83b7\u53d6\u7518\u7279\u56fe\u6570\u636e", description="\u83b7\u53d6\u9879\u76ee\u7518\u7279\u56fe\u89c6\u56fe\u6570\u636e")
    public R<?> gantt(@PathVariable String projectId) {
        long start = System.currentTimeMillis();
        List<GanttTaskDTO> gantt = this.projectService.getGanttData(projectId);
        log.info("[Performance] Gantt API, projectId={}, cost={}ms", (Object)projectId, (Object)(System.currentTimeMillis() - start));
        return R.ok(gantt);
    }

    @SaCheckPermission(value = {"oa:project:query"})
    @GetMapping(value={"/calendar/{projectId}"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u83b7\u53d6\u65e5\u5386\u4e8b\u4ef6", description="\u83b7\u53d6\u9879\u76ee\u65e5\u5386\u89c6\u56fe\u6570\u636e")
    public R<?> calendar(@PathVariable String projectId, @Parameter(description="\u5f00\u59cb\u65e5\u671f") @RequestParam(required=false) String startDate, @Parameter(description="\u7ed3\u675f\u65e5\u671f") @RequestParam(required=false) String endDate) {
        long start = System.currentTimeMillis();
        List<CalendarEventDTO> events = this.projectService.getCalendarEvents(projectId, startDate, endDate);
        log.info("[Performance] Calendar API, projectId={}, cost={}ms", (Object)projectId, (Object)(System.currentTimeMillis() - start));
        return R.ok(events);
    }

    @SaCheckPermission(value = {"oa:project:query"})
    @GetMapping(value={"/statistics"})
    @RateLimiter(name="rate:oa:project")
    @Operation(summary="\u83b7\u53d6\u9879\u76ee\u7edf\u8ba1", description="\u83b7\u53d6\u9879\u76ee\u7edf\u8ba1\u9762\u677f\u6570\u636e")
    public R<?> statistics() {
        long start = System.currentTimeMillis();
        String userId = this.getCurrentUserId();
        ProjectStatisticsDTO stats = this.projectService.getProjectStatistics(userId);
        log.info("[Performance] Statistics API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)stats);
    }

    private String getCurrentUserId() {
        // 20261016-chenweihua-安全加固：原实现 catch 后兜底返回 "1"（租户管理员 userId），
        // 叠加 /fe/oa-c/** 的匿名放行，匿名请求会以管理员身份读取项目统计与日历数据。
        // 改为不吞异常：未登录时由 Sa-Token 抛 NotLoginException，统一按 401 处理。
        return StpUtil.getLoginIdAsString();
    }

    private String getCurrentUserName() {
        // 20261016-chenweihua-安全加固：同上，移除 "\u7ba1\u7406\u5458"（管理员）兜底。
        return StpUtil.getLoginIdAsString();
    }

    private String getCurrentUserPhoto() {
        try {
            return StpUtil.getLoginIdAsString();
        }
        catch (Exception e) {
            return null;
        }
    }

    @Generated
    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }
}

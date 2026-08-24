package org.flowengine.oaproject.controller.project;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.controller.project.dto.ProjectCreateDTO;
import org.flowengine.oaproject.controller.project.dto.ProjectQueryDTO;
import org.flowengine.oaproject.controller.project.dto.ProjectUpdateDTO;
import org.flowengine.oaproject.controller.project.dto.ProjectStageCreateDTO;
import org.flowengine.oaproject.controller.project.dto.ProjectStageUpdateDTO;
import org.flowengine.oaproject.controller.project.dto.ProjectMemberDTO;
import org.flowengine.oaproject.controller.project.vo.ProjectStatsVO;
import org.flowengine.oaproject.controller.project.vo.ProjectVO;
import org.flowengine.oaproject.controller.project.vo.ProjectStageVO;
import org.flowengine.oaproject.controller.project.vo.ProjectMemberVO;
import org.flowengine.oaproject.controller.project.service.ProjectService;
import org.flowengine.oaproject.controller.project.service.ProjectStageService;
import org.flowengine.oaproject.controller.project.service.ProjectMemberService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 项目管理Controller（DDD 分层：API/Web 层）
 *
 * <p>本类遵循 Clean Architecture / DDD 分层原则：
 * <ul>
 *   <li>仅负责接收 HTTP 请求、参数校验、调用应用层服务、返回响应</li>
 *   <li>业务逻辑委托给 {@link ProjectService}、{@link ProjectStageService}、{@link ProjectMemberService}</li>
 *   <li>数据对象使用 {@link ProjectVO}、{@link ProjectCreateDTO} 等传输对象</li>
 * </ul>
 *
 * @author 陈伟华
 */
@RestController("oaprojectProjectController")
@RequiredArgsConstructor
@RequestMapping("/oa/project")
@Tag(name = "项目管理", description = "项目主控制器：项目CRUD、阶段管理、成员管理")
public class ProjectController {

    private static final Logger log = LoggerFactory.getLogger(ProjectController.class);

    private final ProjectService projectService;
    private final ProjectStageService stageService;
    private final ProjectMemberService memberService;

    // ==================== 项目基础管理 ====================

    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "分页查询项目列表")
    public R<List<ProjectVO>> queryProjectList(
            @RequestParam(required = false) String projectName,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "10") int pageSize) {
        ProjectQueryDTO query = new ProjectQueryDTO(projectName, status);
        return R.ok(projectService.queryProjectPage(query, pageNo, pageSize).getRecords());
    }

    @SaCheckLogin
    @GetMapping("/detail/{id}")
    @Operation(summary = "查询项目详情")
    public R<ProjectVO> getProjectDetail(@PathVariable Long id) {
        return R.ok(projectService.getProjectDetail(id));
    }

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建项目")
    public R<ProjectVO> createProject(@Valid @RequestBody ProjectCreateDTO dto) {
        Long userId = getCurrentUserId();
        return R.ok(projectService.createProject(dto, userId));
    }

    @SaCheckLogin
    @PostMapping("/update")
    @Operation(summary = "更新项目")
    public R<ProjectVO> updateProject(@Valid @RequestBody ProjectUpdateDTO dto) {
        Long userId = getCurrentUserId();
        return R.ok(projectService.updateProject(dto, userId));
    }

    @SaCheckLogin
    @PostMapping("/delete/{id}")
    @Operation(summary = "删除项目")
    public R<Void> deleteProject(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        projectService.deleteProject(id, userId);
        return R.ok();
    }

    @SaCheckLogin
    @PostMapping("/lock/{id}")
    @Operation(summary = "锁定项目")
    public R<Void> lockProject(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        projectService.lockProject(id, userId);
        return R.ok();
    }

    @SaCheckLogin
    @PostMapping("/unlock/{id}")
    @Operation(summary = "解锁项目")
    public R<Void> unlockProject(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        projectService.unlockProject(id, userId);
        return R.ok();
    }

    @SaCheckLogin
    @GetMapping("/stats")
    @Operation(summary = "获取项目统计")
    public R<ProjectStatsVO> getProjectStats() {
        return R.ok(projectService.getProjectStats());
    }

    @SaCheckLogin
    @GetMapping("/sub/list/{parentId}")
    @Operation(summary = "获取子项目列表")
    public R<List<ProjectVO>> getSubProjectList(@PathVariable Long parentId) {
        return R.ok(projectService.getSubProjectList(parentId));
    }

    @SaCheckLogin
    @GetMapping("/top/list")
    @Operation(summary = "获取顶级项目列表")
    public R<List<ProjectVO>> getTopLevelProjectList() {
        return R.ok(projectService.getTopLevelProjectList());
    }

    @SaCheckLogin
    @GetMapping("/ancestor/list/{projectId}")
    @Operation(summary = "获取祖先项目列表")
    public R<List<ProjectVO>> getAncestorProjectList(@PathVariable Long projectId) {
        return R.ok(projectService.getAncestorProjectList(projectId));
    }

    @SaCheckLogin
    @GetMapping("/tree/{projectId}")
    @Operation(summary = "获取项目树")
    public R<List<ProjectVO>> getProjectTree(@PathVariable Long projectId) {
        return R.ok(projectService.getProjectTree(projectId));
    }

    @SaCheckLogin
    @PostMapping("/sub/create")
    @Operation(summary = "创建子项目")
    public R<Long> createSubProject(@RequestParam Long parentId,
                                    @Valid @RequestBody ProjectCreateDTO dto) {
        Long userId = getCurrentUserId();
        return R.ok(projectService.createSubProject(dto, parentId, userId));
    }

    @SaCheckLogin
    @PostMapping("/move")
    @Operation(summary = "移动项目")
    public R<Void> moveProject(@RequestParam Long projectId,
                                @RequestParam(required = false) Long newParentId) {
        Long userId = getCurrentUserId();
        projectService.moveProject(projectId, newParentId, userId);
        return R.ok();
    }

    @SaCheckLogin
    @GetMapping("/breadcrumb/{projectId}")
    @Operation(summary = "获取项目面包屑")
    public R<String> getProjectBreadcrumb(@PathVariable Long projectId) {
        return R.ok("获取成功", projectService.getProjectBreadcrumb(projectId));
    }

    @SaCheckLogin
    @GetMapping("/calendar")
    @Operation(summary = "获取日期范围内的项目")
    public R<List<ProjectVO>> getProjectsByDateRange(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        return R.ok(projectService.getProjectsByDateRange(startDate, endDate));
    }

    // ==================== 项目阶段管理 ====================

    @SaCheckLogin
    @GetMapping("/stage/{projectId}")
    @Operation(summary = "获取项目阶段列表")
    public R<List<ProjectStageVO>> getStageList(@PathVariable Long projectId) {
        long start = System.currentTimeMillis();
        List<ProjectStageVO> stages = stageService.getStageList(projectId);
        log.info("[Performance] ProjectStageList query, projectId={}, cost={}ms", projectId, System.currentTimeMillis() - start);
        return R.ok(stages);
    }

    @SaCheckLogin
    @PostMapping("/stage")
    @Operation(summary = "创建项目阶段")
    public R<Long> createStage(@Valid @RequestBody ProjectStageCreateDTO dto) {
        long start = System.currentTimeMillis();
        Long userId = getCurrentUserId();
        Long stageId = stageService.createStage(dto, userId);
        log.info("[Performance] ProjectStage created, id={}, cost={}ms", stageId, System.currentTimeMillis() - start);
        return R.ok(stageId);
    }

    @SaCheckLogin
    @PutMapping("/stage/{id}")
    @Operation(summary = "更新项目阶段")
    public R<Void> updateStage(@PathVariable Long id, @Valid @RequestBody ProjectStageUpdateDTO dto) {
        long start = System.currentTimeMillis();
        Long userId = getCurrentUserId();
        stageService.updateStage(id, dto, userId);
        log.info("[Performance] ProjectStage updated, id={}, cost={}ms", id, System.currentTimeMillis() - start);
        return R.ok();
    }

    @SaCheckLogin
    @DeleteMapping("/stage/{id}")
    @Operation(summary = "删除项目阶段")
    public R<Void> deleteStage(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        stageService.deleteStage(id, userId);
        return R.ok();
    }

    // ==================== 项目成员管理 ====================

    @SaCheckLogin
    @GetMapping("/{id}/member")
    @Operation(summary = "获取项目成员列表")
    public R<List<ProjectMemberVO>> getMemberList(@PathVariable Long id) {
        long start = System.currentTimeMillis();
        List<ProjectMemberVO> members = memberService.getMemberList(id);
        log.info("[Performance] ProjectMemberList query, projectId={}, cost={}ms", id, System.currentTimeMillis() - start);
        return R.ok(members);
    }

    @SaCheckLogin
    @PostMapping("/{id}/member")
    @Operation(summary = "添加项目成员")
    public R<Long> addMember(@PathVariable Long id, @Valid @RequestBody ProjectMemberDTO dto) {
        long start = System.currentTimeMillis();
        Long userId = getCurrentUserId();
        Long memberId = memberService.addMember(id, dto, userId);
        log.info("[Performance] ProjectMember added, id={}, cost={}ms", memberId, System.currentTimeMillis() - start);
        return R.ok(memberId);
    }

    @SaCheckLogin
    @PutMapping("/member/{memberId}")
    @Operation(summary = "更新项目成员")
    public R<Void> updateMember(@PathVariable Long memberId, @Valid @RequestBody ProjectMemberDTO dto) {
        Long userId = getCurrentUserId();
        memberService.updateMember(memberId, dto, userId);
        return R.ok();
    }

    @SaCheckLogin
    @DeleteMapping("/{id}/member/{memberId}")
    @Operation(summary = "删除项目成员")
    public R<Void> deleteMember(@PathVariable Long id, @PathVariable Long memberId) {
        Long userId = getCurrentUserId();
        memberService.deleteMember(memberId, userId);
        return R.ok();
    }

    @SaCheckLogin
    @PostMapping("/{id}/member/batch")
    @Operation(summary = "批量添加项目成员")
    public R<Void> batchAddMember(@PathVariable Long id, @RequestBody List<ProjectMemberDTO> members) {
        Long userId = getCurrentUserId();
        memberService.batchAddMember(id, members, userId);
        return R.ok();
    }

    @SaCheckLogin
    @PostMapping("/{id}/member/quit")
    @Operation(summary = "退出项目")
    public R<Void> quitProject(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        memberService.quitProject(id, userId);
        return R.ok();
    }

    /**
     * 获取当前用户ID
     */
    private Long getCurrentUserId() {
        try {
            return Long.parseLong(String.valueOf(
                    cn.dev33.satoken.stp.StpUtil.getLoginIdAsLong()));
        } catch (Exception e) {
            return 1L;
        }
    }
}

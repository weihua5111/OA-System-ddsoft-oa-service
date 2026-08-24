package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.flowengine.admin.application.oa.project.service.OaProjectAppService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * OA项目管理REST API
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RestController("feOaProjectController")
@RequiredArgsConstructor
@RequestMapping("/fe/oa/project")
@Tag(name = "OA项目管理", description = "项目管理相关接口")
public class OaProjectController {

    private final OaProjectAppService projectAppService;

    @GetMapping("/list")
    @Operation(summary = "获取项目列表")
    public R<ProjectListResp> list(ProjectQueryDTO query) {
        log.info("查询项目列表: keyword={}, status={}", query.getKeyword(), query.getStatus());
        ProjectListResp resp = projectAppService.listProjects(query);
        return R.ok(resp);
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取项目详情")
    public R<ProjectDetailDTO> getDetail(
            @Parameter(description = "项目ID") @PathVariable String id) {
        log.info("获取项目详情: id={}", id);
        ProjectDetailDTO detail = projectAppService.getProjectDetail(id);
        return R.ok(detail);
    }

    @PostMapping
    @Operation(summary = "创建项目")
    public R<String> create(@Validated @RequestBody ProjectCreateDTO dto) {
        log.info("创建项目: name={}", dto.getName());
        String id = projectAppService.createProject(dto);
        return R.ok("创建成功", id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新项目")
    public R<Void> update(
            @Parameter(description = "项目ID") @PathVariable String id,
            @Validated @RequestBody ProjectCreateDTO dto) {
        log.info("更新项目: id={}", id);
        projectAppService.updateProject(id, dto);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除项目")
    public R<Void> delete(
            @Parameter(description = "项目ID") @PathVariable String id) {
        log.info("删除项目: id={}", id);
        projectAppService.deleteProject(id);
        return R.ok();
    }

    @PutMapping("/{id}/start")
    @Operation(summary = "启动项目")
    public R<Void> start(
            @Parameter(description = "项目ID") @PathVariable String id) {
        log.info("启动项目: id={}", id);
        projectAppService.startProject(id);
        return R.ok();
    }

    @PutMapping("/{id}/suspend")
    @Operation(summary = "暂停项目")
    public R<Void> suspend(
            @Parameter(description = "项目ID") @PathVariable String id) {
        log.info("暂停项目: id={}", id);
        projectAppService.suspendProject(id);
        return R.ok();
    }

    @PutMapping("/{id}/resume")
    @Operation(summary = "恢复项目")
    public R<Void> resume(
            @Parameter(description = "项目ID") @PathVariable String id) {
        log.info("恢复项目: id={}", id);
        projectAppService.resumeProject(id);
        return R.ok();
    }

    @PutMapping("/{id}/complete")
    @Operation(summary = "完成项目")
    public R<Void> complete(
            @Parameter(description = "项目ID") @PathVariable String id) {
        log.info("完成项目: id={}", id);
        projectAppService.completeProject(id);
        return R.ok();
    }

    @PutMapping("/{id}/favorite")
    @Operation(summary = "收藏项目")
    public R<Void> favorite(
            @Parameter(description = "项目ID") @PathVariable String id) {
        log.info("收藏项目: id={}", id);
        projectAppService.favoriteProject(id);
        return R.ok();
    }

    @PutMapping("/{id}/unfavorite")
    @Operation(summary = "取消收藏项目")
    public R<Void> unfavorite(
            @Parameter(description = "项目ID") @PathVariable String id) {
        log.info("取消收藏项目: id={}", id);
        projectAppService.unfavoriteProject(id);
        return R.ok();
    }

    @GetMapping("/statistics")
    @Operation(summary = "获取项目统计数据")
    public R<ProjectStatisticsDTO> getStatistics() {
        log.info("获取项目统计数据");
        ProjectStatisticsDTO statistics = projectAppService.getStatistics();
        return R.ok(statistics);
    }

    @GetMapping("/status/dict")
    @Operation(summary = "获取项目状态字典")
    public R<List<Map<String, String>>> getStatusDict() {
        List<Map<String, String>> dict = projectAppService.getStatusDict();
        return R.ok(dict);
    }

    @GetMapping("/type/dict")
    @Operation(summary = "获取项目类型字典")
    public R<List<Map<String, String>>> getTypeDict() {
        List<Map<String, String>> dict = projectAppService.getTypeDict();
        return R.ok(dict);
    }

    @GetMapping("/{id}/members")
    @Operation(summary = "获取项目成员列表")
    public R<List<ProjectMemberDTO>> getMembers(
            @Parameter(description = "项目ID") @PathVariable String id) {
        log.info("获取项目成员列表: projectId={}", id);
        List<ProjectMemberDTO> members = projectAppService.listProjectMembers(id);
        return R.ok(members);
    }

    @PostMapping("/member")
    @Operation(summary = "添加项目成员")
    public R<String> addMember(@Validated @RequestBody ProjectMemberCreateDTO dto) {
        log.info("添加项目成员: projectId={}, userId={}", dto.getProjectId(), dto.getUserId());
        String memberId = projectAppService.addProjectMember(dto);
        return R.ok("添加成功", memberId);
    }

    @DeleteMapping("/member")
    @Operation(summary = "移除项目成员")
    public R<Void> removeMember(
            @Parameter(description = "项目ID") @RequestParam String projectId,
            @Parameter(description = "用户ID") @RequestParam String userId) {
        log.info("移除项目成员: projectId={}, userId={}", projectId, userId);
        projectAppService.removeProjectMember(projectId, userId);
        return R.ok();
    }

    @GetMapping("/analysis")
    @Operation(summary = "获取项目分析数据")
    public R<ProjectAnalysisDTO> getAnalysisData() {
        log.info("获取项目分析数据");
        ProjectAnalysisDTO analysis = projectAppService.getAnalysisData();
        return R.ok(analysis);
    }

    @GetMapping("/homeData")
    @Operation(summary = "获取首页综合数据")
    public R<ProjectHomeDataDTO> getHomeData() {
        log.info("获取首页综合数据");
        ProjectHomeDataDTO homeData = projectAppService.getHomeData();
        return R.ok(homeData);
    }

    @GetMapping("/member/workload/{projectId}")
    @Operation(summary = "获取项目成员工作量统计")
    public R<List<MemberWorkloadDTO>> getMemberWorkload(
            @Parameter(description = "项目ID") @PathVariable String projectId) {
        log.info("获取项目成员工作量: projectId={}", projectId);
        List<MemberWorkloadDTO> workloads = projectAppService.getMemberWorkload(projectId);
        return R.ok(workloads);
    }
}

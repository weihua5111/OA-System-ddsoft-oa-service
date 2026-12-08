package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.WorkGroupDTO;
import org.flowengine.admin.application.home.dto.WorkGroupMemberDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 工作小组REST API
 * 提供工作小组列表和小组成员进度
 *
 */
@Slf4j
@RestController("feWorkGroupController")
@RequiredArgsConstructor
@RequestMapping("/fe/group")
@Tag(name = "工作小组", description = "工作小组接口")
@SaCheckLogin
public class WorkGroupController {

    private final HomeDashboardAppService dashboardAppService;

    /**
     * 获取工作小组列表
     *
     * @return 工作小组列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取工作小组列表", description = "获取所有工作小组列表")
    public R<List<WorkGroupDTO>> getGroupList() {
        log.info("获取工作小组列表");
        List<WorkGroupDTO> groups = dashboardAppService.getWorkGroupList();
        return R.ok(groups);
    }

    /**
     * 获取小组成员进度
     *
     * @param groupId 小组ID
     * @return 小组成员进度列表
     */
    @GetMapping("/members")
    @Operation(summary = "获取小组成员进度", description = "获取指定工作小组的成员任务进度")
    public R<List<WorkGroupMemberDTO>> getGroupMembers(
            @Parameter(description = "小组ID") @RequestParam String groupId) {
        log.info("获取小组成员进度: groupId={}", groupId);
        List<WorkGroupMemberDTO> members = dashboardAppService.getGroupMembers(groupId);
        return R.ok(members);
    }
}

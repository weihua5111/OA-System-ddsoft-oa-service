package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.application.service.TeamApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 团队下拉接口（20261104-chenweihua 联调补端点）。
 *
 * <p>用途：目标表单「所属团队」下拉。OKR 模块无独立团队表，
 * 数据从 fe_okr_objective 反推部门 id；正式版应接 sys_dept 域。
 */
@Slf4j
@RestController("okrTeamController")
@RequestMapping("/okr/team")
@RequiredArgsConstructor
public class TeamController {

    private final TeamApplicationService teamService;

    /** 团队列表（下拉用） */
    @SaCheckPermission("okr:cycle:list")
    @GetMapping("/list")
    public R<List<TeamApplicationService.TeamOption>> list() {
        return R.ok(teamService.listTeams());
    }
}

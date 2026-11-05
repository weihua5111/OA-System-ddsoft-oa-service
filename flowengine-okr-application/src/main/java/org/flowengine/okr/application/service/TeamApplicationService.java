package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 团队下拉应用服务（20261104-chenweihua 联调补端点）。
 *
 * <p>OKR 模块<b>不维护独立团队表</b>——团队即部门，部门数据在 sys_dept 域。
 * 联调阶段从 fe_okr_objective 反推「出现过哪些部门」，避免跨域依赖。
 * 正式版应改为通过 OkrDeptScopeGateway 调 sys_dept 域拿部门名。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TeamApplicationService {

    private final FeOkrObjectiveRepository objectiveRepository;

    /**
     * 团队列表（下拉用）。
     *
     * @return 每个出现过的部门一条，id=deptId，name=联调占位名
     */
    public List<TeamOption> listTeams() {
        List<Long> deptIds = objectiveRepository.selectDistinctDeptIds();
        return deptIds.stream()
                .map(deptId -> new TeamOption(deptId, "部门 " + deptId))
                .toList();
    }

    /**
     * 团队下拉选项。
     *
     * @param id   部门 id（对齐 fe_okr_objective.dept_id）
     * @param name 部门名称（联调阶段为占位，正式应取 sys_dept.dept_name）
     */
    public record TeamOption(Long id, String name) {
    }
}

package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.OkrDeptScopeRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 团队下拉应用服务（20261104-chenweihua 联调补端点）。
 *
 * <p>OKR 模块<b>不维护独立团队表</b>——团队即部门，部门数据在 sys_dept 域。
 * 选项从 fe_okr_objective 反推「出现过哪些部门」，名称回 sys_dept 取。
 *
 * <p>20261106-chenweihua：原先直接拼「部门 {deptId}」当名称，界面上显示的是自造文案而不是
 * sys_dept 的配置口径（同一个部门在别处叫「研发中心」、在这里叫「部门 103」）。现改为批量取真实名称。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TeamApplicationService {

    private final FeOkrObjectiveRepository objectiveRepository;

    private final OkrDeptScopeRepository deptScopeRepository;

    /**
     * 团队列表（下拉用）。
     *
     * <p>部门已从 sys_dept 撤销（或名称为空）的 id 不进选项：宁可少一项，
     * 也不给界面一个无法在系统里对应到任何部门的假名字。
     *
     * @return 每个出现过且仍存在的部门一条，id=deptId，name=sys_dept.dept_name
     */
    public List<TeamOption> listTeams() {
        List<Long> deptIds = objectiveRepository.selectDistinctDeptIds();
        Map<Long, String> names = deptScopeRepository.mapNames(deptIds);
        return deptIds.stream()
                .filter(names::containsKey)
                .map(deptId -> new TeamOption(deptId, names.get(deptId)))
                .toList();
    }

    /**
     * 团队下拉选项。
     *
     * @param id   部门 id（对齐 fe_okr_objective.dept_id）
     * @param name 部门名称，取自 sys_dept.dept_name
     */
    public record TeamOption(Long id, String name) {
    }
}

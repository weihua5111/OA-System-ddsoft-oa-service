package org.flowengine.okr.application.service;

import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.OkrDeptScopeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 团队下拉测试。
 *
 * <p>20261106-chenweihua：这个下拉曾经输出「部门 103」这种自造名称——
 * 同一个部门在系统别处叫「研发中心」，在这里叫「部门 103」，界面显示的
 * 不是 sys_dept 的配置口径。本类把两条钉子钉住：
 * ① 名称必须来自部门主数据；② 部门主数据里查不到的 id 不进选项
 * （宁可少一项，也不给一个对不上任何部门的假名字）。
 */
@Tag("dev")
@DisplayName("OKR 团队下拉")
class TeamApplicationServiceTest {

    private StubObjectiveRepository objectiveRepo;
    private StubDeptScopeRepository deptRepo;
    private TeamApplicationService service;

    @BeforeEach
    void setUp() {
        objectiveRepo = new StubObjectiveRepository();
        deptRepo = new StubDeptScopeRepository();
        service = new TeamApplicationService(objectiveRepo, deptRepo);
    }

    @Nested
    @Tag("dev")
    @DisplayName("名称来源")
    class NameSource {

        @Test
        @Tag("dev")
        @DisplayName("名称取 sys_dept.dept_name，不是「部门 + id」的占位文案")
        void nameComesFromDeptMaster() {
            objectiveRepo.distinctDeptIds = List.of(101L, 102L);
            deptRepo.names.put(101L, "研发中心");
            deptRepo.names.put(102L, "交付中心");

            List<TeamApplicationService.TeamOption> teams = service.listTeams();

            assertEquals(2, teams.size());
            assertEquals("研发中心", teams.get(0).name());
            assertEquals("交付中心", teams.get(1).name());
        }

        @Test
        @Tag("dev")
        @DisplayName("选项顺序跟随反推出来的部门顺序，前端不做二次排序也能稳定")
        void keepsSourceOrder() {
            objectiveRepo.distinctDeptIds = List.of(102L, 101L);
            deptRepo.names.put(101L, "研发中心");
            deptRepo.names.put(102L, "交付中心");

            assertEquals(List.of("交付中心", "研发中心"),
                    service.listTeams().stream().map(TeamApplicationService.TeamOption::name).toList());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("不可显示的部门")
    class Unresolvable {

        @Test
        @Tag("dev")
        @DisplayName("部门已从 sys_dept 撤销 → 不进下拉（而不是回退成「部门 103」）")
        void dropsMissingDept() {
            objectiveRepo.distinctDeptIds = List.of(101L, 903L);
            deptRepo.names.put(101L, "研发中心");

            List<TeamApplicationService.TeamOption> teams = service.listTeams();

            assertEquals(1, teams.size());
            assertEquals(101L, teams.get(0).id());
        }

        @Test
        @Tag("dev")
        @DisplayName("还没有任何目标带部门 → 空列表，不给一个空选项")
        void emptyWhenNoDeptUsed() {
            objectiveRepo.distinctDeptIds = List.of();
            assertTrue(service.listTeams().isEmpty());
        }
    }

    // ---------- 内存桩 ----------

    private static class StubObjectiveRepository implements FeOkrObjectiveRepository {
        List<Long> distinctDeptIds = List.of();

        @Override
        public List<Long> selectDistinctDeptIds() {
            return distinctDeptIds;
        }

        @Override
        public FeOkrObjective selectById(Long id) {
            return null;
        }

        @Override
        public List<FeOkrObjective> selectByIds(Collection<Long> ids) {
            return List.of();
        }

        @Override
        public List<FeOkrObjective> selectByCycleId(Long cycleId) {
            return List.of();
        }

        @Override
        public List<FeOkrObjective> selectByCycleAndOwner(Long cycleId, Long ownerId) {
            return List.of();
        }

        @Override
        public List<FeOkrObjective> selectByCycleAndDept(Long cycleId, Collection<Long> deptIds) {
            return List.of();
        }

        @Override
        public List<FeOkrObjective> selectByParentId(Long parentId) {
            return List.of();
        }

        @Override
        public PageResult<FeOkrObjective> selectPage(int pageNum, int pageSize, Long cycleId, Long ownerId,
                                                     Long deptId, String status, String keyword,
                                                     Long scopeUserId,
                                                     java.util.Collection<Long> collaboratorObjectiveIds) {
            return PageResult.of(List.of(), 0L, pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrObjective objective) {
            return objective.getId();
        }

        @Override
        public int update(FeOkrObjective objective) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public long countByCycleAndOwner(Long cycleId, Long ownerId) {
            return 0;
        }
    }

    private static class StubDeptScopeRepository implements OkrDeptScopeRepository {
        final Map<Long, String> names = new HashMap<>();

        @Override
        public List<Long> resolveDeptIds(Long deptId) {
            return deptId == null ? List.of() : List.of(deptId);
        }

        @Override
        public Map<Long, String> mapNames(Collection<Long> deptIds) {
            Map<Long, String> hit = new HashMap<>();
            for (Long deptId : deptIds) {
                String name = names.get(deptId);
                if (name != null) {
                    hit.put(deptId, name);
                }
            }
            return hit;
        }
    }
}

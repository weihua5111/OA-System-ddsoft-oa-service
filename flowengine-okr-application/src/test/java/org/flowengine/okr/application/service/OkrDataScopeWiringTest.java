package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.flowengine.okr.application.support.OkrTestChangeRecorder;
import org.flowengine.okr.application.support.OkrTestRelationRepos;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 数据权限<b>接线</b>测试（方案 §4 M10）。
 *
 * <p>20261010-chenweihua：本组测试与 {@code OkrDataScopeApplierTest} 守的不是同一件事：
 * <ul>
 *   <li>Applier 测试保证「判定逻辑对」——条件算得准；</li>
 *   <li><b>本组保证「服务真的调了它」</b>——这是数据权限最常见的失效方式：
 *       条件算对了、没接线，权限整个失效，且不报错、无日志、从接口表现也看不出来。</li>
 * </ul>
 *
 * <p>因此每条用例的形态都是「用一个受限的 Resolver 调服务，断言拿不到不该拿的数据」。
 * 如果哪天有人重构时把某个查询链路里的 applier 调用删掉，这里会立刻变红。
 *
 * <p>另一个被固定下来的决策：<b>越权读详情抛异常</b>而不是返回 null/空。
 * 详情返回空会被调用方当成「已删除」，把权限问题伪装成数据问题。
 *
 * <p>本文件自带最小桩（不复用其他测试的私有内部类），这样这条链路的
 * 依赖面完全可见——接线测试最怕的就是「共享桩里偷偷放宽了条件」。
 */
@Tag("dev")
@DisplayName("数据权限接线")
class OkrDataScopeWiringTest {

    private static final Long MY_DEPT = 100L;
    private static final Long OTHER_DEPT = 200L;
    private static final Long MY_USER = 7L;

    private ObjectiveStub objectiveRepository;
    private CycleStub cycleRepository;
    private ObjectiveApplicationService service;

    @BeforeEach
    void setUp() {
        objectiveRepository = new ObjectiveStub();
        cycleRepository = new CycleStub();
        cycleRepository.store(new FeOkrCycle().setId(100L).setCycleName("2026Q4")
                .setStatus("active").setWeekCount(13).setDelFlag("0"));

        objectiveRepository.store(objective(1L, MY_DEPT, "1", 11L));      // 本部门
        objectiveRepository.store(objective(2L, OTHER_DEPT, "0", 12L));   // 别人部门，非公开
        objectiveRepository.store(objective(3L, OTHER_DEPT, "1", 13L));   // 别人部门，公开墙
        objectiveRepository.store(objective(4L, null, "0", 14L));         // 无部门归属的脏数据

        service = build(Scopes.permissive());
    }

    private ObjectiveApplicationService build(OkrDataScopeResolver resolver) {
        // 20261107-chenweihua：协作人与回复只在目标自身的协作链路有意义，
        // 本组测的是「数据权限有没有接线」，注入空实现即可。
        return new ObjectiveApplicationService(objectiveRepository, new KeyResultStub(),
                cycleRepository, OkrTestRelationRepos.emptyCollaborators(),
                OkrTestRelationRepos.emptyReplies(), resolver, new OkrTestChangeRecorder().recorder());
    }

    private FeOkrObjective objective(Long id, Long deptId, String isPublic, Long ownerId) {
        return new FeOkrObjective().setId(id).setCycleId(100L).setTitle("O" + id)
                .setOwnerId(ownerId).setDeptId(deptId).setIsPublic(isPublic)
                .setWeight(new BigDecimal("10")).setLevel(1).setParentId(0L)
                .setStatus("active").setDelFlag("0");
    }

    @Nested
    @Tag("dev")
    @DisplayName("详情越权")
    class Detail {

        @Test
        @Tag("dev")
        @DisplayName("本部门目标：可读")
        void shouldReadOwnDept() {
            service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            assertEquals(1L, service.detail(1L).getId());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 跨部门目标：抛异常（不是返回 null——那会把权限问题伪装成数据问题）")
        void shouldThrowOnCrossDept() {
            service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(2L));
            assertTrue(ex.getMessage().contains("无权"), "报错文案必须说明是权限问题，实际：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("跨部门但上了公开墙：可读（方案 §4 M10 公开墙要求）")
        void shouldReadPublicObjectiveOfOtherDept() {
            service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            assertEquals(3L, service.detail(3L).getId(), "公开墙是 M10 明确要求的例外");
        }

        @Test
        @Tag("dev")
        @DisplayName("ALL 档位：任何目标都可读")
        void shouldReadAllWhenPermissive() {
            service = build(Scopes.permissive());

            assertEquals(2L, service.detail(2L).getId());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("列表收窄")
    class Listing {

        @Test
        @Tag("dev")
        @DisplayName("对齐树只含本部门 + 公开的目标，不含别人部门的非公开目标")
        void treeShouldExcludeOtherDept() {
            service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            List<Long> ids = service.listByCycle(100L).stream().map(FeOkrObjective::getId).toList();
            assertTrue(ids.contains(1L), "本部门目标必须可见");
            assertTrue(ids.contains(3L), "公开目标必须可见");
            assertTrue(!ids.contains(2L), "别的部门的非公开目标不能出现，实际：" + ids);
            assertTrue(!ids.contains(4L), "无部门归属的脏数据必须被拒，不能因为「没法比较」而放行");
        }

        @Test
        @Tag("dev")
        @DisplayName("ALL 档位：全部可见（含脏数据）")
        void treeShouldShowAllWhenPermissive() {
            service = build(Scopes.permissive());

            assertEquals(4, service.listByCycle(100L).size());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 deniesAll（账号没部门）：列表为空，绝不退化成全公司可见")
        void shouldReturnEmptyWhenDeptUnresolvable() {
            service = build(Scopes.deptUnresolvable(MY_USER));

            PageResult<FeOkrObjective> page = service.page(1, 10, 100L, null, null, null, null);
            assertTrue(page.getRows().isEmpty(),
                    "拿不到部门时必须返回空，不能把空集合丢给 SQL 从而取消过滤");
            assertEquals(0L, page.getTotal());
        }

        @Test
        @Tag("dev")
        @DisplayName("分页指定本部门：看得到")
        void pageShouldAllowOwnDept() {
            service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            PageResult<FeOkrObjective> page = service.page(1, 10, 100L, null, MY_DEPT, null, null);
            assertEquals(1, page.getRows().size());
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 分页指定别人的部门：只留下该部门里我本来就能看的")
        void pageShouldDenyOtherDept() {
            service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            PageResult<FeOkrObjective> page = service.page(1, 10, 100L, null, OTHER_DEPT, null, null);
            List<Long> ids = page.getRows().stream().map(FeOkrObjective::getId).toList();
            assertTrue(!ids.contains(2L), "部门 200 里的非公开目标不能因为「前端传了这个部门」就出现");
            assertTrue(ids.contains(3L),
                    "2 号看不到、3 号（公开墙）看得到，与不传部门时的口径必须一致：" + ids);
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 分页不指定部门：按可见部门收窄，而非返回全公司")
        void pageShouldNarrowWhenDeptOmitted() {
            service = build(Scopes.forDept(List.of(MY_DEPT), MY_USER, MY_DEPT));

            PageResult<FeOkrObjective> page = service.page(1, 10, 100L, null, null, null, null);
            List<Long> ids = page.getRows().stream().map(FeOkrObjective::getId).toList();
            assertTrue(ids.contains(1L), "本部门目标应可见，实际：" + ids);
            assertTrue(!ids.contains(2L), "「不传部门」= 看我能看的全部，不是看全部");
            assertEquals(page.getRows().size(), (int) page.getTotal(),
                    "内存分页的 total 必须与实际行数一致，否则分页条自相矛盾");
        }

        @Test
        @Tag("dev")
        @DisplayName("🔴 SELF 档位：ownerId 被强制成当前用户（传别人的 ownerId 无效）")
        void selfScopeShouldForceOwner() {
            service = build(Scopes.forUser(MY_USER));

            // 目标 ownerId 是 11/12/13/14，都不是 7，因此按本人收窄后必然为空
            PageResult<FeOkrObjective> page = service.page(1, 10, 100L, 12L, null, null, null);
            assertTrue(page.getRows().isEmpty(), "调用方传别人的 ownerId 不能绕过「仅本人」");
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("写路径不受影响")
    class WriteUnaffected {

        @Test
        @Tag("dev")
        @DisplayName("创建目标在 ALL 档位下正常（写路径不该被数据权限误伤）")
        void createShouldStillWork() {
            service = build(Scopes.permissive());

            Long id = service.create(objective(90L, MY_DEPT, "0", MY_USER));
            assertEquals(90L, id);
        }
    }

    private static class ObjectiveStub implements FeOkrObjectiveRepository {
        private final List<FeOkrObjective> store = new ArrayList<>();

        void store(FeOkrObjective o) {
            store.add(o);
        }

        @Override public FeOkrObjective selectById(Long id) {
            return store.stream().filter(o -> id.equals(o.getId())).findFirst().orElse(null);
        }
        @Override public List<FeOkrObjective> selectByIds(Collection<Long> ids) {
            return store.stream().filter(o -> ids.contains(o.getId())).toList();
        }
        @Override public List<FeOkrObjective> selectByCycleId(Long cycleId) {
            return store.stream().filter(o -> cycleId.equals(o.getCycleId())).toList();
        }
        @Override public List<FeOkrObjective> selectByCycleAndOwner(Long cycleId, Long ownerId) {
            return store.stream().filter(o -> cycleId.equals(o.getCycleId())
                    && ownerId.equals(o.getOwnerId())).toList();
        }
        @Override public List<FeOkrObjective> selectByCycleAndDept(Long cycleId, Collection<Long> deptIds) {
            return store.stream().filter(o -> cycleId.equals(o.getCycleId())
                    && deptIds.contains(o.getDeptId())).toList();
        }
        @Override public List<FeOkrObjective> selectByParentId(Long parentId) {
            return store.stream().filter(o -> parentId.equals(o.getParentId())).toList();
        }
        @Override public PageResult<FeOkrObjective> selectPage(int p, int s, Long c, Long ow,
                                                               Long d, String st, String kw,
                                                               Long scopeUserId,
                                                               Collection<Long> collaboratorObjectiveIds) {
            // 桩必须复刻仓库的过滤语义，否则「分页收窄」这类用例会假绿：
            // 无论传什么 deptId 都返回全部，断言就看不出服务有没有真的把条件传下去。
            // 20261107-chenweihua：SELF 档位改由 (owner = 我 OR id ∈ 我协作的目标) 表达，
            // 这里省掉 OR 分支，「协作人可看」就永远不会被本组测试验证。
            List<FeOkrObjective> rows = store.stream()
                    .filter(o -> c == null || c.equals(o.getCycleId()))
                    .filter(o -> ow == null || ow.equals(o.getOwnerId()))
                    .filter(o -> scopeUserId == null || scopeUserId.equals(o.getOwnerId())
                            || (collaboratorObjectiveIds != null && collaboratorObjectiveIds.contains(o.getId())))
                    .filter(o -> d == null || d.equals(o.getDeptId()))
                    .filter(o -> st == null || st.equals(o.getStatus()))
                    .filter(o -> kw == null || (o.getTitle() != null && o.getTitle().contains(kw)))
                    .toList();
            int from = Math.min(rows.size(), Math.max(0, (Math.max(1, p) - 1) * s));
            int to = Math.min(rows.size(), from + s);
            return PageResult.of(rows.subList(from, to), rows.size(), p, s);
        }
        @Override public Long insert(FeOkrObjective o) {
            if (o.getId() == null) { o.setId((long) store.size() + 1000); }
            store.add(o);
            return o.getId();
        }
        @Override public int update(FeOkrObjective o) {
            FeOkrObjective e = selectById(o.getId());
            if (e == null) { return 0; }
            store.set(store.indexOf(e), o);
            return 1;
        }
        @Override public int deleteById(Long id) {
            FeOkrObjective e = selectById(id);
            if (e == null) { return 0; }
            e.setDelFlag("1");
            return 1;
        }
        @Override public long countByCycleAndOwner(Long cycleId, Long ownerId) {
            return selectByCycleAndOwner(cycleId, ownerId).size();
        }

        @Override public List<Long> selectDistinctDeptIds() {
            return store.stream().map(FeOkrObjective::getDeptId).distinct().toList();
        }
    }

    private static class KeyResultStub implements FeOkrKeyResultRepository {
        @Override public FeOkrKeyResult selectById(Long id) { return null; }
        @Override public List<FeOkrKeyResult> selectByIds(Collection<Long> ids) { return List.of(); }
        @Override public List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId) { return List.of(); }
        @Override public List<FeOkrKeyResult> selectByObjectiveIds(Collection<Long> ids) { return List.of(); }
        @Override public List<FeOkrKeyResult> selectByCycleId(Long cycleId) { return List.of(); }
        @Override public PageResult<FeOkrKeyResult> selectPage(int p, int s, Long c, Long o,
                                                               Long ow, String st, String kw) {
            return PageResult.empty(p, s);
        }
        @Override public Long insert(FeOkrKeyResult k) { return k.getId(); }
        @Override public int update(FeOkrKeyResult k) { return 1; }
        @Override public int deleteById(Long id) { return 1; }
        @Override public long countByObjectiveId(Long objectiveId) { return 0; }
    }

    private static class CycleStub implements FeOkrCycleRepository {
        private final List<FeOkrCycle> store = new ArrayList<>();

        void store(FeOkrCycle c) { store.add(c); }

        @Override public FeOkrCycle selectById(Long id) {
            return store.stream().filter(c -> id.equals(c.getId())).findFirst().orElse(null);
        }
        @Override public FeOkrCycle selectCurrent() { return null; }
        @Override public PageResult<FeOkrCycle> selectPage(int p, int s, String st, String kw) {
            return PageResult.empty(p, s);
        }
        @Override public List<FeOkrCycle> selectAll() { return List.copyOf(store); }
        @Override public Long insert(FeOkrCycle c) { store.add(c); return c.getId(); }
        @Override public int update(FeOkrCycle c) { return 1; }
        @Override public int deleteById(Long id) { return 1; }
        @Override public int clearCurrentExcept(Long keepId) { return 0; }
    }
}

package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrBlocker;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.entity.FeOkrScore;
import org.flowengine.okr.domain.repository.FeOkrBlockerRepository;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.application.support.OkrChangeRecorder;
import org.flowengine.okr.application.support.OkrTestChangeRecorder;
import org.flowengine.okr.application.support.OkrTestRelationRepos;
import org.flowengine.okr.domain.enums.ObjectiveVisibilityEnum;
import org.flowengine.okr.domain.repository.FeOkrScoreRepository;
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
 * M10 数据权限接线测试：<b>KR / 阻塞项 / 评分三条链路</b>。
 *
 * <p>20261010-chenweihua：本类的存在理由是——{@code OkrDataScopeFilter}（S6-C）
 * 早就写好了，但如果没有被任何查询链路调用，权限就是「条件正确、一处未接」的全裸状态。
 * 这种失败不报错、不打日志、从接口表面完全看不出来（越权者只会看到比预想更多的数据），
 * 是权限类缺陷里最危险的一种。
 *
 * <p>因此这里断言的不是「过滤器算得对」（那由 {@code OkrDataScopeApplierTest} 覆盖），
 * 而是<b>「链路真的把过滤器接上了」</b>：换个部门身份去看，能看到的行数必须变少；
 * 拿不到可见范围时必须整段为空，且<b>绝不能退化成全公司数据</b>。
 *
 * <p>⚠️ 桩仓库只复刻「按字段检索」，不复刻权限——权限必须由被测服务施加。
 * 若哪天有人把权限下推到了 SQL（那本身不是坏事），这些用例会失效，
 * 届时应改为在桩里断言「收到的参数确实被收窄了」，而不是直接删掉。
 */
@Tag("dev")
@DisplayName("M10 数据权限接线：KR / 阻塞项 / 评分")
class KrBlockerScoreDataScopeTest {

    private static final Long CYCLE = 100L;
    private static final Long DEPT_A = 10L;
    private static final Long DEPT_B = 20L;

    /** 本部门目标（DEPT_A） */
    private static final Long OBJ_A = 300L;
    /** 他部门目标（DEPT_B） */
    private static final Long OBJ_B = 301L;
    /** 他部门但「全公司可见（company）」档的目标：六档放行，KR 侧不该再判无权 */
    private static final Long OBJ_COMPANY = 302L;

    /**
     * 可见部门只有 DEPT_A。
     */
    private ScopeFixture fixture;

    private void setUpVisibleOnlyDeptA() {
        fixture = new ScopeFixture(Scopes.forDept(List.of(DEPT_A), 1L, DEPT_A));
    }

    // ------------------------------------------------------------------
    // KR 链路
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("KR 详情 / 列表 / 分页")
    class KeyResultChain {

        @Test
        @DisplayName("详情：本部门 KR 可见")
        void detailShouldAllowOwnDept() {
            setUpVisibleOnlyDeptA();
            Long krId = fixture.krOn(OBJ_A, DEPT_A, 1L);
            assertEquals(krId, fixture.krService().detail(krId).getId());
        }

        @Test
        @DisplayName("详情：他部门 KR 必须抛权限异常，而不是返回 null")
        void detailShouldThrowOnCrossDept() {
            setUpVisibleOnlyDeptA();
            Long krId = fixture.krOn(OBJ_B, DEPT_B, 9L);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> fixture.krService().detail(krId));
            // 抛异常而非返回空：调用方能区分「不存在」和「无权」，
            // 否则前端会把越权当成数据缺失静默处理
            assertTrue(ex.getMessage().contains("无权"), "错误信息应说明是无权，实际：" + ex.getMessage());
        }

        @Test
        @DisplayName("详情：KR 自身无 dept 时回退判所属目标部门")
        void detailShouldFallBackToParentObjectiveDept() {
            setUpVisibleOnlyDeptA();
            // KR 的 deptId 为空（历史数据），但挂在 DEPT_B 的目标下 ⇒ 应按 DEPT_B 判定为不可见
            Long krId = fixture.krOn(OBJ_B, null, 9L);
            assertThrows(ServiceException.class, () -> fixture.krService().detail(krId),
                    "KR 无 dept 时应回退到目标部门，不能因『比较不了』而放行");
        }

        @Test
        @DisplayName("列表：他部门目标的 KR 不得通过 objectiveId 被拉出")
        void listByObjectiveShouldRejectForeignObjective() {
            setUpVisibleOnlyDeptA();
            fixture.krOn(OBJ_B, DEPT_B, 9L);
            // 这正是绕过路径：知道 objectiveId 就能拿到该目标下全部 KR
            assertThrows(ServiceException.class, () -> fixture.krService().listByObjective(OBJ_B));
        }

        @Test
        @DisplayName("列表：只返回本部门目标下的 KR")
        void listByObjectiveShouldReturnOnlyVisible() {
            setUpVisibleOnlyDeptA();
            fixture.krOn(OBJ_A, DEPT_A, 1L);
            fixture.krOn(OBJ_A, DEPT_A, 2L);
            fixture.krOn(OBJ_B, DEPT_B, 9L);
            List<FeOkrKeyResult> rows = fixture.krService().listByObjective(OBJ_A);
            assertEquals(2, rows.size());
            assertTrue(rows.stream().allMatch(kr -> DEPT_A.equals(kr.getDeptId())));
        }

        @Test
        @DisplayName("分页：其他部门的 KR 不得混入（不传 deptId 也不放大）")
        void pageShouldNotLeakOtherDept() {
            setUpVisibleOnlyDeptA();
            fixture.krOn(OBJ_A, DEPT_A, 1L);
            fixture.krOn(OBJ_B, DEPT_B, 9L);
            PageResult<FeOkrKeyResult> result = fixture.krService()
                    .page(1, 20, CYCLE, null, null, null, null);
            assertEquals(1, result.getRows().size(), "只应有本部门那一条");
            // total 必须与过滤后的行数一致，否则前端分页器会显示一个不存在的总数
            assertEquals(1L, result.getTotal(), "total 必须基于过滤后的集合计算");
        }

        @Test
        @DisplayName("分页：拿不到可见范围时整段为空，绝不退化成全公司")
        void pageShouldBeEmptyWhenDeniesAll() {
            fixture = new ScopeFixture(Scopes.deptUnresolvable(1L));
            fixture.krOn(OBJ_A, DEPT_A, 1L);
            PageResult<FeOkrKeyResult> result = fixture.krService()
                    .page(1, 20, CYCLE, null, null, null, null);
            assertTrue(result.getRows().isEmpty(), "deniesAll 必须短路，否则空 IN () 被 SQL 忽略会放出全公司数据");
            assertEquals(0L, result.getTotal());
        }

        @Test
        @DisplayName("详情：所属目标是 company 档时放行（六档口径必须覆盖 KR 详情）")
        void detailShouldAllowKrUnderCompanyObjective() {
            setUpVisibleOnlyDeptA();
            // KR 自己在 DEPT_B、负责人是 9 号：按重构前 KR 侧那两条判据（部门 / 负责人）必然越权；
            // 但它挂的目标是全公司可见 ⇒ 目标六档放行 ⇒ KR 详情不能再报「无权访问」
            Long krId = fixture.krOn(fixture.companyObjectiveInOtherDept(), DEPT_B, 9L);
            assertEquals(krId, fixture.krService().detail(krId).getId());
        }

        @Test
        @DisplayName("详情：SELF 档位不得因同部门而看到他人 KR")
        void detailSelfShouldNotWidenByDept() {
            fixture = new ScopeFixture(Scopes.forUser(1L));
            // 20261110-chenweihua（审计 C10 延伸）：前提修正——原来把 KR 挂在 OBJ_A 上，
            // 而 OBJ_A 的负责人就是登录人本人，六档里「作者恒可读」⇒ 目标可读 ⇒ 其下 KR 一并放行。
            // 那是「目标归属」带来的可见，不是本条要否证的「部门放大」，故换成
            // 「同部门、他人负责」的目标，断言与命题（同部门的他人 KR 仍不可见）保持不变。
            Long otherKr = fixture.krOn(fixture.objectiveIn(DEPT_A, 2L), DEPT_A, 2L);
            assertThrows(ServiceException.class, () -> fixture.krService().detail(otherKr),
                    "仅本人档位下，同部门的他人 KR 也不可见");
        }
    }

    // ------------------------------------------------------------------
    // 阻塞项链路
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("风险看板：未了结阻塞项")
    class BlockerChain {

        @Test
        @DisplayName("只返回本部门阻塞项")
        void listOpenShouldFilterForeignDept() {
            setUpVisibleOnlyDeptA();
            fixture.blocker(DEPT_A, 1L);
            fixture.blocker(DEPT_B, 9L);
            fixture.blocker(DEPT_B, 9L);
            List<FeOkrBlocker> rows = fixture.blockerService().listOpen(CYCLE, null);
            assertEquals(1, rows.size(), "不传 deptId 表示『看我能看的全部』，不是『看全部』");
            assertEquals(DEPT_A, rows.get(0).getDeptId());
        }

        @Test
        @DisplayName("显式请求无权部门：拒绝该参数，而不是忽略它后放大范围")
        void listOpenShouldRejectForeignDeptParam() {
            setUpVisibleOnlyDeptA();
            fixture.blocker(DEPT_B, 9L);
            assertTrue(fixture.blockerService().listOpen(CYCLE, DEPT_B).isEmpty(),
                    "请求了无权部门应返回空，绝不能退化成忽略参数、回全量");
        }

        @Test
        @DisplayName("拿不到可见范围：整个看板为空")
        void listOpenShouldBeEmptyWhenDeniesAll() {
            fixture = new ScopeFixture(Scopes.deptUnresolvable(1L));
            fixture.blocker(DEPT_A, 1L);
            assertTrue(fixture.blockerService().listOpen(CYCLE, null).isEmpty());
        }

        @Test
        @DisplayName("显式请求本部门：正常返回")
        void listOpenShouldHonourVisibleDeptParam() {
            setUpVisibleOnlyDeptA();
            fixture.blocker(DEPT_A, 1L);
            assertEquals(1, fixture.blockerService().listOpen(CYCLE, DEPT_A).size());
        }
    }

    // ------------------------------------------------------------------
    // 评分链路
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("评分表")
    class ScoreChain {

        @Test
        @DisplayName("评分表只含可见 KR，避免『目标看不到但分数查得到』")
        void scoreSheetShouldExcludeForeignKr() {
            setUpVisibleOnlyDeptA();
            Long own = fixture.krOn(OBJ_A, DEPT_A, 1L);
            Long foreign = fixture.krOn(OBJ_B, DEPT_B, 9L);
            fixture.score(own, "80", null);
            fixture.score(foreign, "95", null);
            List<ScoreApplicationService.CycleScoreRow> rows = fixture.scoreService().scoreSheet(CYCLE);
            assertEquals(1, rows.size(), "他部门 KR 的分数属于绩效信息，不得出现在本部门视角的评分表里");
            assertEquals(own, rows.get(0).keyResultId());
        }

        @Test
        @DisplayName("拿不到可见范围：整表为空，而不是照常算")
        void scoreSheetShouldBeEmptyWhenDeniesAll() {
            fixture = new ScopeFixture(Scopes.deptUnresolvable(1L));
            Long own = fixture.krOn(OBJ_A, DEPT_A, 1L);
            fixture.score(own, "80", null);
            assertTrue(fixture.scoreService().scoreSheet(CYCLE).isEmpty());
        }

        @Test
        @DisplayName("SELF 档位：只出本人的分数")
        void scoreSheetSelfShouldOnlyContainOwnRows() {
            fixture = new ScopeFixture(Scopes.forUser(1L));
            Long mine = fixture.krOn(OBJ_A, DEPT_A, 1L);
            Long colleague = fixture.krOn(OBJ_A, DEPT_A, 2L);
            fixture.score(mine, "80", null);
            fixture.score(colleague, "95", null);
            List<ScoreApplicationService.CycleScoreRow> rows = fixture.scoreService().scoreSheet(CYCLE);
            assertEquals(1, rows.size());
            assertEquals(mine, rows.get(0).keyResultId());
        }
    }

    // ------------------------------------------------------------------
    // 测试夹具：自成一体的桩，刻意不复用其他测试类的桩
    // ------------------------------------------------------------------

    /**
     * 20261010-chenweihua：为什么每个数据权限测试类各写一套桩？
     * 复用别人的桩，等于把「别人关心什么过滤条件」也一起继承过来。
     * 一旦有人放宽了共享桩的过滤，本类的权限用例会静默变为假绿——
     * 而假绿的权限测试比没有权限测试更危险，因为它给人一种「验过了」的错觉。
     */
    private static final class ScopeFixture {

        private final ObjectiveStub objectiveRepo = new ObjectiveStub();
        private final KeyResultStub krRepo = new KeyResultStub();
        private final CycleStub cycleRepo = new CycleStub();
        private final BlockerStub blockerRepo = new BlockerStub();
        private final ScoreStub scoreRepo = new ScoreStub();
        private final org.flowengine.okr.application.support.OkrDataScopeResolver resolver;

        private long krSeq = 200L;
        /** 额外目标的 id 起点，避开 OBJ_A / OBJ_B / OBJ_COMPANY */
        private long objSeq = 400L;

        private ScopeFixture(org.flowengine.okr.application.support.OkrDataScopeResolver resolver) {
            this.resolver = resolver;
            cycleRepo.store(new FeOkrCycle().setId(CYCLE).setCycleName("2026 Q4")
                    .setStatus("active").setDelFlag("0"));
            objectiveRepo.store(newObjective(OBJ_A, DEPT_A, 1L));
            objectiveRepo.store(newObjective(OBJ_B, DEPT_B, 9L));
        }

        private static FeOkrObjective newObjective(Long id, Long deptId, Long ownerId) {
            return new FeOkrObjective().setId(id).setCycleId(CYCLE).setDeptId(deptId)
                    .setOwnerId(ownerId).setIsPublic("0").setStatus("active").setDelFlag("0");
        }

        /**
         * 真实的目标服务（六档判据）。
         *
         * <p>20261110-chenweihua（审计 C10 延伸）：KR 侧可见性收敛成一份判据后，
         * 「所属目标可读吗」必须让真的六档说了算。这里<b>不能</b>用
         * {@code Scopes.ignoreVisibility()} 那种空桩：桩一律判不可读，等于把本类要防的
         * 「越权放开」和「该看被挡」两个方向一起掩盖掉，权限用例会假绿。
         * 协作人 / 回复两个仓库用中立空桩，让 participate、invited 两档恒不命中，
         * 判据对本类夹具（visibility 未设置的目标）就退化成「公开墙 / 部门 / 负责人」，
         * 与既有断言逐条等价；company 档那条新用例正是靠这份真服务才跑得起来。
         */
        private ObjectiveApplicationService objectiveService() {
            return new ObjectiveApplicationService(objectiveRepo, krRepo, cycleRepo,
                    OkrTestRelationRepos.emptyCollaborators(), OkrTestRelationRepos.emptyReplies(),
                    resolver, silentRecorder());
        }

        /**
         * 他部门（DEPT_B）但档位是「全公司可见 company」的目标，返回其 id。
         *
         * <p>专门造这种数据：目标全员可见，可 KR 自己的部门与负责人都不在我的范围内——
         * 旧的 KR 侧判据在这里必然报无权，六档口径下应当放行。
         */
        private Long companyObjectiveInOtherDept() {
            objectiveRepo.store(newObjective(OBJ_COMPANY, DEPT_B, 9L)
                    .setVisibility(ObjectiveVisibilityEnum.COMPANY.getCode()));
            return OBJ_COMPANY;
        }

        /**
         * 再造一条目标（指定部门与负责人，档位未设置＝按既有口径判），返回其 id。
         *
         * <p>20261110-chenweihua：需要「同部门、但目标与我无关」这种前提时用。
         * 六档里「作者恒可读」会把我自己目标下的 KR 一并放行，那是<b>目标归属</b>放大，
         * 不能拿来验<b>部门</b>维度。
         */
        private Long objectiveIn(Long deptId, Long ownerId) {
            Long id = objSeq++;
            objectiveRepo.store(newObjective(id, deptId, ownerId));
            return id;
        }

        private Long krOn(Long objectiveId, Long deptId, Long ownerId) {
            Long id = krSeq++;
            krRepo.store(new FeOkrKeyResult().setId(id).setObjectiveId(objectiveId).setCycleId(CYCLE)
                    .setDeptId(deptId).setOwnerId(ownerId).setTitle("KR-" + id)
                    .setWeight(BigDecimal.ONE).setStatus("active")
                    .setStartValue(BigDecimal.ZERO).setTargetValue(new BigDecimal("100"))
                    .setCurrentValue(new BigDecimal("50"))
                    .setMetricType("numeric").setDirection("increase").setDelFlag("0"));
            return id;
        }

        private void blocker(Long deptId, Long ownerId) {
            FeOkrBlocker b = new FeOkrBlocker();
            b.setId(krSeq++);
            b.setCycleId(CYCLE);
            b.setDeptId(deptId);
            b.setOwnerId(ownerId);
            b.setTitle("阻塞-" + b.getId());
            b.setStatus("open");
            b.setDelFlag("0");
            blockerRepo.store(b);
        }

        private void score(Long krId, String suggest, String fin) {
            FeOkrScore s = new FeOkrScore();
            s.setId(krSeq++);
            s.setKeyResultId(krId);
            s.setSuggestScore(new BigDecimal(suggest));
            s.setFinalScore(fin == null ? null : new BigDecimal(fin));
            scoreRepo.store(s);
        }

        /** 本类只验可见性过滤，留痕不参与断言，注入一个无人查看的留痕器即可 */
        private static OkrChangeRecorder silentRecorder() {
            return new OkrTestChangeRecorder().recorder();
        }

        private KeyResultApplicationService krService() {
            // 计划层服务传 null：本夹具只跑数据范围断言，不调 createWithPlans
            return new KeyResultApplicationService(krRepo, objectiveRepo, cycleRepo, resolver,
                    silentRecorder(), null, objectiveService());
        }

        private BlockerApplicationService blockerService() {
            return new BlockerApplicationService(blockerRepo, krRepo, cycleRepo, resolver, silentRecorder());
        }

        private ScoreApplicationService scoreService() {
            return new ScoreApplicationService(scoreRepo, krRepo, resolver, silentRecorder());
        }
    }

    // --- 各桩仓库：只复刻「按字段检索」语义，权限由被测服务的可见性过滤施加 ---

    /**
     * 20261010-chenweihua：桩只实现接口的全部方法，但把「与本次断言无关」的方法
     * 简化成返回值。刻意<b>不</b>在桩里做任何权限过滤——一旦桩也过滤，
     * 用例变绿时我们无法判断到底是服务接上了权限，还是桩替它挡掉了。
     */
    private static final class ObjectiveStub implements FeOkrObjectiveRepository {
        private final List<FeOkrObjective> rows = new ArrayList<>();

        void store(FeOkrObjective o) {
            rows.add(o);
        }

        @Override
        public FeOkrObjective selectById(Long id) {
            return rows.stream().filter(o -> id.equals(o.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrObjective> selectByIds(Collection<Long> ids) {
            return rows.stream().filter(o -> ids.contains(o.getId())).toList();
        }

        @Override
        public List<FeOkrObjective> selectByCycleId(Long cycleId) {
            return rows.stream().filter(o -> cycleId.equals(o.getCycleId())).toList();
        }

        @Override
        public List<FeOkrObjective> selectByCycleAndOwner(Long cycleId, Long ownerId) {
            return rows.stream()
                    .filter(o -> cycleId.equals(o.getCycleId()) && ownerId.equals(o.getOwnerId()))
                    .toList();
        }

        @Override
        public List<FeOkrObjective> selectByCycleAndDept(Long cycleId, Collection<Long> deptIds) {
            return rows.stream()
                    .filter(o -> cycleId.equals(o.getCycleId()) && deptIds.contains(o.getDeptId()))
                    .toList();
        }

        @Override
        public List<FeOkrObjective> selectByParentId(Long parentId) {
            return rows.stream().filter(o -> parentId.equals(o.getParentId())).toList();
        }

        @Override
        public PageResult<FeOkrObjective> selectPage(int pageNum, int pageSize, Long cycleId, Long ownerId,
                                                      Long deptId, String status, String keyword,
                                                      Long scopeUserId,
                                                      java.util.Collection<Long> collaboratorObjectiveIds) {
            List<FeOkrObjective> f = rows.stream()
                    .filter(o -> cycleId == null || cycleId.equals(o.getCycleId()))
                    .filter(o -> ownerId == null || ownerId.equals(o.getOwnerId()))
                    // 20261107-chenweihua：SELF 档位下 (owner = 我 OR id ∈ 我协作的目标)，
                    // 少了这支 OR，「协作人可看」在本类里就是死代码
                    .filter(o -> scopeUserId == null || scopeUserId.equals(o.getOwnerId())
                            || (collaboratorObjectiveIds != null && collaboratorObjectiveIds.contains(o.getId())))
                    .filter(o -> deptId == null || deptId.equals(o.getDeptId()))
                    .toList();
            return PageResult.of(f, (long) f.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrObjective objective) {
            rows.add(objective);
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
            return rows.stream()
                    .filter(o -> cycleId.equals(o.getCycleId()) && ownerId.equals(o.getOwnerId()))
                    .count();
        }

        @Override
        public List<Long> selectDistinctDeptIds() {
            return rows.stream().map(FeOkrObjective::getDeptId).distinct().toList();
        }
    }

    private static final class KeyResultStub implements FeOkrKeyResultRepository {
        private final List<FeOkrKeyResult> rows = new ArrayList<>();

        void store(FeOkrKeyResult k) {
            rows.add(k);
        }

        @Override
        public FeOkrKeyResult selectById(Long id) {
            return rows.stream().filter(k -> id.equals(k.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrKeyResult> selectByIds(Collection<Long> ids) {
            return rows.stream().filter(k -> ids.contains(k.getId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId) {
            return rows.stream().filter(k -> objectiveId.equals(k.getObjectiveId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByObjectiveIds(Collection<Long> objectiveIds) {
            return rows.stream().filter(k -> objectiveIds.contains(k.getObjectiveId())).toList();
        }

        @Override
        public List<FeOkrKeyResult> selectByCycleId(Long cycleId) {
            return rows.stream().filter(k -> cycleId.equals(k.getCycleId())).toList();
        }

        @Override
        public PageResult<FeOkrKeyResult> selectPage(int pageNum, int pageSize, Long cycleId, Long objectiveId,
                                                      Long ownerId, String status, String keyword) {
            // ⚠️ 桩必须复刻仓库的过滤语义（含分页），否则「分页收窄」类用例会假绿
            List<FeOkrKeyResult> f = rows.stream()
                    .filter(k -> cycleId == null || cycleId.equals(k.getCycleId()))
                    .filter(k -> objectiveId == null || objectiveId.equals(k.getObjectiveId()))
                    .filter(k -> ownerId == null || ownerId.equals(k.getOwnerId()))
                    .filter(k -> status == null || status.equals(k.getStatus()))
                    .toList();
            return PageResult.of(f, (long) f.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrKeyResult keyResult) {
            rows.add(keyResult);
            return keyResult.getId();
        }

        @Override
        public int update(FeOkrKeyResult keyResult) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public long countByObjectiveId(Long objectiveId) {
            return rows.stream().filter(k -> objectiveId.equals(k.getObjectiveId())).count();
        }
    }

    private static final class CycleStub implements FeOkrCycleRepository {
        private final List<FeOkrCycle> rows = new ArrayList<>();

        void store(FeOkrCycle c) {
            rows.add(c);
        }

        @Override
        public FeOkrCycle selectById(Long id) {
            return rows.stream().filter(c -> id.equals(c.getId())).findFirst().orElse(null);
        }

        @Override
        public FeOkrCycle selectCurrent() {
            return rows.stream().filter(c -> "1".equals(c.getIsCurrent())).findFirst().orElse(null);
        }

        @Override
        public PageResult<FeOkrCycle> selectPage(int pageNum, int pageSize, String status, String keyword) {
            List<FeOkrCycle> f = rows.stream()
                    .filter(c -> status == null || status.equals(c.getStatus()))
                    .toList();
            return PageResult.of(f, (long) f.size(), pageNum, pageSize);
        }

        @Override
        public List<FeOkrCycle> selectAll() {
            return List.copyOf(rows);
        }

        @Override
        public Long insert(FeOkrCycle cycle) {
            rows.add(cycle);
            return cycle.getId();
        }

        @Override
        public int update(FeOkrCycle cycle) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public int clearCurrentExcept(Long keepId) {
            return 1;
        }
    }

    private static final class BlockerStub implements FeOkrBlockerRepository {
        private final List<FeOkrBlocker> rows = new ArrayList<>();

        void store(FeOkrBlocker b) {
            rows.add(b);
        }

        @Override
        public FeOkrBlocker selectById(Long id) {
            return rows.stream().filter(b -> id.equals(b.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrBlocker> selectByKeyResultId(Long keyResultId) {
            return rows.stream().filter(b -> keyResultId.equals(b.getKeyResultId())).toList();
        }

        @Override
        public List<FeOkrBlocker> selectByKeyResultIds(Collection<Long> keyResultIds) {
            return rows.stream().filter(b -> keyResultIds.contains(b.getKeyResultId())).toList();
        }

        /**
         * ⚠️ 刻意「没有权限约束」——真实的 {@code selectOpenByCycle} 也是如此
         * （只有 deptId 非空时才收窄）。这正是必须在 {@code BlockerApplicationService}
         * 上层再过滤一次的原因：桩若替它挡掉，这个真实风险就被测试掩盖了。
         */
        @Override
        public List<FeOkrBlocker> selectOpenByCycle(Long cycleId, Long deptId) {
            return rows.stream()
                    .filter(b -> cycleId.equals(b.getCycleId()))
                    .filter(b -> deptId == null || deptId.equals(b.getDeptId()))
                    .toList();
        }

        @Override
        public PageResult<FeOkrBlocker> selectPage(int pageNum, int pageSize, Long cycleId, Long keyResultId,
                                                    String status, String severity) {
            List<FeOkrBlocker> f = rows.stream()
                    .filter(b -> cycleId == null || cycleId.equals(b.getCycleId()))
                    .toList();
            return PageResult.of(f, (long) f.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrBlocker blocker) {
            rows.add(blocker);
            return blocker.getId();
        }

        @Override
        public int update(FeOkrBlocker blocker) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }
    }

    private static final class ScoreStub implements FeOkrScoreRepository {
        private final List<FeOkrScore> rows = new ArrayList<>();

        void store(FeOkrScore s) {
            rows.add(s);
        }

        @Override
        public FeOkrScore selectById(Long id) {
            return rows.stream().filter(s -> id.equals(s.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrScore> selectByCycleId(Long cycleId) {
            // 评分表不直接按周期查评分，这里按 KR 归属周期近似即可（本类用例的 KR 同周期）
            return List.copyOf(rows);
        }

        @Override
        public FeOkrScore selectByKeyResultId(Long keyResultId) {
            return rows.stream().filter(s -> keyResultId.equals(s.getKeyResultId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrScore> selectByKeyResultIds(Collection<Long> keyResultIds) {
            return rows.stream().filter(s -> keyResultIds.contains(s.getKeyResultId())).toList();
        }

        @Override
        public PageResult<FeOkrScore> selectPage(int pageNum, int pageSize, Long cycleId, String targetType,
                                                  Long deptId) {
            return PageResult.of(List.copyOf(rows), (long) rows.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrScore score) {
            rows.add(score);
            return score.getId();
        }

        @Override
        public int update(FeOkrScore score) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public int deleteByKeyResultId(Long keyResultId) {
            return 1;
        }
    }
}

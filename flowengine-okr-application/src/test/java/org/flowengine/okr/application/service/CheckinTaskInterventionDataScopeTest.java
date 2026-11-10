package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.application.support.OkrTestChangeRecorder;
import org.flowengine.okr.application.support.OkrTestPlanRepos;
import org.flowengine.okr.application.support.OkrTestRelationRepos;
import org.flowengine.okr.domain.enums.ObjectiveVisibilityEnum;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.entity.FeOkrCheckin;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.domain.gateway.OkrProjectBriefDTO;
import org.flowengine.okr.domain.gateway.OkrProjectGateway;
import org.flowengine.okr.domain.gateway.OkrTaskBriefDTO;
import org.flowengine.okr.domain.gateway.OkrTaskCreateCmd;
import org.flowengine.okr.domain.gateway.OkrTaskGateway;
import org.flowengine.okr.domain.repository.FeOkrChangeLogRepository;
import org.flowengine.okr.domain.repository.FeOkrCheckinRepository;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.FeOkrTaskLinkRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M10 数据权限接线测试：<b>打卡 / 任务关联 / 中期干预</b>三条链路。
 *
 * <p>20261010-chenweihua：这三条链路此前都没有任何数据权限判定，且都<b>不属于</b>
 * 「一看就很敏感」的类型，因此最容易被漏掉：
 * <ul>
 *   <li><b>打卡历史</b>：逐周指标读数 + 信心度 + 进度描述。单看一条无害，
 *       连起来是「一个部门这几周过得好不好」的完整画像。</li>
 *   <li><b>任务关联</b>：任务标题里常含客户名/项目代号；反向的
 *       「这个任务属于哪个 KR」还是一个跨部门探测入口。</li>
 *   <li><b>干预决策</b>：含 operatorName 与 changeReason——「谁认定谁需要纠偏」，
 *       是对人的判断，跨部门可见性应当最低。</li>
 * </ul>
 *
 * <p>各测试类的桩独立编写，不复用——共享桩一旦被放宽，权限用例会静默假绿。
 */
@Tag("dev")
@DisplayName("M10 数据权限接线：打卡 / 任务关联 / 干预")
class CheckinTaskInterventionDataScopeTest {

    private static final Long CYCLE = 100L;
    private static final Long DEPT_A = 10L;
    private static final Long DEPT_B = 20L;

    // ------------------------------------------------------------------
    // 打卡
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("打卡历史 / 信心度 / 分页")
    class CheckinChain {

        @Test
        @DisplayName("history：他部门 KR 的打卡历史必须拒绝")
        void historyShouldRejectForeignKr() {
            Fx f = Fx.visibleDeptA();
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> f.checkinService().history(f.foreignKrId));
            assertTrue(ex.getMessage().contains("无权"), "实际：" + ex.getMessage());
        }

        @Test
        @DisplayName("history：本部门 KR 正常返回")
        void historyShouldAllowOwnKr() {
            Fx f = Fx.visibleDeptA();
            assertEquals(1, f.checkinService().history(f.myKrId).size());
        }

        @Test
        @DisplayName("latestConfidence：他部门 KR 归一为空（不抛异常，避免变成存在性探测）")
        void latestConfidenceShouldBeEmptyForForeignKr() {
            Fx f = Fx.visibleDeptA();
            // 刻意断言「空」而不是「抛异常」：抛异常会区分出「存在但无权」，
            // 与「存在且无打卡」表现不同，反而可用于枚举 KR id
            assertTrue(f.checkinService().latestConfidence(f.foreignKrId).isEmpty());
        }

        @Test
        @DisplayName("latestConfidence：不存在的 KR 同样安静返回空（原契约不得被打破）")
        void latestConfidenceShouldStayQuietForMissingKr() {
            Fx f = Fx.visibleDeptA();
            assertTrue(f.checkinService().latestConfidence(999999L).isEmpty());
        }

        @Test
        @DisplayName("page：只统计可见 KR 的打卡，total 与行数一致")
        void pageShouldOnlyCountVisible() {
            Fx f = Fx.visibleDeptA();
            PageResult<FeOkrCheckin> page = f.checkinService().page(1, 20, CYCLE, null, null);
            assertEquals(1, page.getRows().size());
            assertEquals(1L, page.getTotal(), "total 必须与过滤后集合一致，否则分页器会多出不存在的页");
        }

        @Test
        @DisplayName("page：指定了无权 KR → 空结果，而不是忽略参数放大范围")
        void pageShouldRejectForeignKrParam() {
            Fx f = Fx.visibleDeptA();
            assertTrue(f.checkinService().page(1, 20, CYCLE, f.foreignKrId, null).getRows().isEmpty());
        }

        @Test
        @DisplayName("deniesAll：历史与分页都为空，不退化成全公司")
        void deniesAllShouldEmptyEverything() {
            Fx f = Fx.deniesAll();
            // history 走「无权即抛」路径：拿不到可见范围时连自己的 KR 也读不了
            assertThrows(ServiceException.class, () -> f.checkinService().history(f.myKrId));
            // page 走「为空」路径：不抛异常，但绝不能返回任何行
            PageResult<FeOkrCheckin> page = f.checkinService().page(1, 20, CYCLE, null, null);
            assertTrue(page.getRows().isEmpty(), "deniesAll 必须短路，否则空 IN () 被忽略会放出全公司打卡");
            assertEquals(0L, page.getTotal());
            // latestConfidence 归一为空
            assertTrue(f.checkinService().latestConfidence(f.myKrId).isEmpty());
        }

        @Test
        @DisplayName("审计 C1：不指定周期的打卡分页直接拒绝，不退化成全公司")
        void pageWithoutCycleMustBeRejected() {
            Fx f = Fx.visibleDeptA();
            // 旧口径把「无周期」当成「不加可见限制」：可见性判定以「可枚举的 KR 集合」为单位,
            // 跨周期没有这个集合，于是整条链路被跳过，任何人都能翻全公司的逐周读数。
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> f.checkinService().page(1, 20, null, null, null));
            assertTrue(ex.getMessage().contains("必须指定周期"), "实际：" + ex.getMessage());
        }

        @Test
        @DisplayName("审计 C2：日历铺格不是可见性豁免口")
        void calendarMustNotBypassVisibility() {
            Fx f = Fx.visibleDeptA();
            // 旧实现只判「KR 存不存在」，凭 id 就能拿到别人关键结果的整月读数与信心度
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> f.checkinService().calendar(f.foreignKrId));
            assertTrue(ex.getMessage().contains("无权"), "实际：" + ex.getMessage());
        }

        @Test
        @DisplayName("审计 C3：提交 / 改值 / 改文案 / 删卡四处写入口都要过可见性")
        void writeSideMustCheckVisibility() {
            Fx f = Fx.visibleDeptA();
            // 打卡 id 2 属于他部门 KR（见 Fx 构造）。这四条在旧实现里都是「按 id 直改，零校验」,
            // 其中提交与改值还会连带改写 KR 的当前值与评分——越权写比越权读危害更大。
            assertForeign(() -> f.checkinService().updateCurrentValue(2L, new BigDecimal("1")), "改值");
            assertForeign(() -> f.checkinService().updateNarrative(2L, "at_risk", "越权填的描述"), "改文案");
            assertForeign(() -> f.checkinService().remove(2L), "删卡");
            assertForeign(() -> f.checkinService().submit(new FeOkrCheckin()
                    .setKeyResultId(f.foreignKrId).setCycleWeek(4).setCurrentValue(new BigDecimal("1"))), "提交");
        }

        /** 断言这段写操作被可见性挡下（文案含「无权」），而不是以「记录不存在」之类的假绿通过。 */
        private void assertForeign(org.junit.jupiter.api.function.Executable action, String what) {
            ServiceException ex = assertThrows(ServiceException.class, action, what + " 未拒绝越权写入");
            assertTrue(ex.getMessage().contains("无权"), what + " 的拒绝原因应为可见性，实际：" + ex.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // 任务关联
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("任务关联展示 / 反向查询 / 报表")
    class TaskLinkChain {

        @Test
        @DisplayName("listTaskBriefs：他部门 KR 的关联任务必须拒绝")
        void listBriefsShouldRejectForeignKr() {
            Fx f = Fx.visibleDeptA();
            assertThrows(ServiceException.class,
                    () -> f.taskLinkService().listTaskBriefs(f.foreignKrId));
        }

        @Test
        @DisplayName("listTaskBriefs：所属目标是 company 档时不再拒（六档必须覆盖任务关联）")
        void listBriefsShouldAllowKrUnderCompanyObjective() {
            Fx f = Fx.visibleDeptA();
            // KR 与目标都在 DEPT_B、负责人 999：重构前 KR 侧只认「KR 部门 / KR 负责人」两条，
            // 这里必然报无权；目标档位是全公司可见 ⇒ 六档放行 ⇒ 关联任务标题该能读出来
            List<OkrTaskBriefDTO> briefs = f.taskLinkService().listTaskBriefs(f.companyObjectiveKrWithTask());
            assertEquals(1, briefs.size(), "目标全公司可见 ⇒ 其下 KR 的关联任务不得被当成越权挡掉");
            assertEquals("本部门任务", briefs.get(0).getTitle());
        }

        @Test
        @DisplayName("listTaskBriefs：本部门 KR 正常，任务标题可见")
        void listBriefsShouldAllowOwnKr() {
            Fx f = Fx.visibleDeptA();
            List<OkrTaskBriefDTO> briefs = f.taskLinkService().listTaskBriefs(f.myKrId);
            assertEquals(1, briefs.size());
            assertEquals("本部门任务", briefs.get(0).getTitle());
        }

        @Test
        @DisplayName("profile：他部门 KR 的关联画像必须拒绝")
        void profileShouldRejectForeignKr() {
            Fx f = Fx.visibleDeptA();
            assertThrows(ServiceException.class,
                    () -> f.taskLinkService().profile(f.foreignKrId));
        }

        @Test
        @DisplayName("listByTask：从任务反查 OKR 时跨部门条目被剔除")
        void listByTaskShouldFilterForeignEntries() {
            Fx f = Fx.visibleDeptA();
            // 同一个任务被挂到两个部门的 KR 上（理论上少见但库层允许），
            // 反向查询只能返回本部门那条
            assertEquals(1, f.taskLinkService().listByTask(Fx.SHARED_TASK_ID).size());
        }

        @Test
        @DisplayName("listByCycle：周期报表只含可见 KR 的关联")
        void listByCycleShouldFilterForeignEntries() {
            Fx f = Fx.visibleDeptA();
            assertEquals(1, f.taskLinkService().listByCycle(CYCLE).size());
        }

        @Test
        @DisplayName("suggest：经 listTaskBriefs 间接受保护")
        void suggestShouldRejectForeignKr() {
            Fx f = Fx.visibleDeptA();
            assertThrows(ServiceException.class,
                    () -> f.taskLinkService().suggest(f.foreignKrId));
        }
    }

    // ------------------------------------------------------------------
    // 中期干预
    // ------------------------------------------------------------------

    @Nested
    @DisplayName("干预决策")
    class InterventionChain {

        @Test
        @DisplayName("listDecisionsByCycle：只保留可见 KR 的决策")
        void listDecisionsShouldFilterForeignKr() {
            Fx f = Fx.visibleDeptA();
            List<MidTermInterventionService.Decision> decisions =
                    f.interventionService().listDecisionsByCycle(CYCLE);
            assertEquals(1, decisions.size(), "他部门的干预决策（含理由与决策人）不得出现在本部门视角");
            assertEquals(f.myKrId, decisions.get(0).keyResultId());
        }

        @Test
        @DisplayName("findDecision：越权探他部门 KR 时归一为空")
        void findDecisionShouldBeEmptyForForeignKr() {
            Fx f = Fx.visibleDeptA();
            // 与 latestConfidence 同理：归一为空避免成为存在性探测
            assertTrue(f.interventionService().findDecision(f.foreignKrId).isEmpty());
        }

        @Test
        @DisplayName("findDecision：本部门 KR 正常返回决策")
        void findDecisionShouldAllowOwnKr() {
            Fx f = Fx.visibleDeptA();
            assertTrue(f.interventionService().findDecision(f.myKrId).isPresent());
        }
    }

    // ------------------------------------------------------------------

    /**
     * 20261010-chenweihua：一个夹具同时装配三条链路的桩，因为它们共享同一套
     * KR / 目标数据。但每条链路的桩<b>各自独立实现</b>，不互借。
     */
    private static final class Fx {

        /** 一个被两个部门 KR 共享的任务 id，用于验证反向查询的收窄 */
        static final Long SHARED_TASK_ID = 7001L;

        final Long myKrId = 501L;
        final Long foreignKrId = 502L;

        private final ObjStub objRepo = new ObjStub();
        private final KrStub krRepo = new KrStub();
        private final CheckinStub checkinRepo = new CheckinStub();
        private final LinkStub linkRepo = new LinkStub();
        private final ChangeLogStub changeLogRepo = new ChangeLogStub();
        private final CycleStub cycleRepo = new CycleStub();
        private final TaskStub taskGateway = new TaskStub();

        private final org.flowengine.okr.application.support.OkrDataScopeResolver resolver;

        private Fx(org.flowengine.okr.application.support.OkrDataScopeResolver resolver) {
            this.resolver = resolver;

            objRepo.store(obj(300L, DEPT_A, 1L));
            objRepo.store(obj(301L, DEPT_B, 999L));

            krRepo.store(kr(myKrId, 300L, DEPT_A, 1L));
            krRepo.store(kr(foreignKrId, 301L, DEPT_B, 999L));

            cycleRepo.store(new FeOkrCycle().setId(CYCLE).setCycleName("2026 Q4")
                    .setStatus("active").setDelFlag("0"));

            // 打卡：两个部门各一条
            checkinRepo.store(new FeOkrCheckin().setId(1L).setKeyResultId(myKrId)
                    .setCycleId(CYCLE).setCycleWeek(3).setCurrentValue(new BigDecimal("55"))
                    .setConfidence("on_track").setDelFlag("0"));
            checkinRepo.store(new FeOkrCheckin().setId(2L).setKeyResultId(foreignKrId)
                    .setCycleId(CYCLE).setCycleWeek(3).setCurrentValue(new BigDecimal("10"))
                    .setConfidence("at_risk").setDelFlag("0"));

            // 任务关联：本部门一条；他部门一条；另有一个任务被两部门共享
            linkRepo.store(link(11L, myKrId, SHARED_TASK_ID));
            linkRepo.store(link(12L, foreignKrId, 7002L));
            linkRepo.store(link(13L, foreignKrId, SHARED_TASK_ID));

            taskGateway.store(SHARED_TASK_ID, "本部门任务");
            taskGateway.store(7002L, "他部门机密任务");

            // 干预决策：两个部门各一条
            changeLogRepo.store(intervention(21L, myKrId, "本部门决策理由"));
            changeLogRepo.store(intervention(22L, foreignKrId, "他部门决策理由"));
        }

        static Fx visibleDeptA() {
            return new Fx(Scopes.forDept(List.of(DEPT_A), 1L, DEPT_A));
        }

        static Fx deniesAll() {
            return new Fx(Scopes.deptUnresolvable(1L));
        }

        CheckinApplicationService checkinService() {
            // 20261110-chenweihua：计划层空桩——本类测数据范围，不带计划，新校验不触发
            return new CheckinApplicationService(checkinRepo, cycleRepo, krRepo,
                    objRepo, resolver, OkrTestPlanRepos.noPlans(), OkrTestPlanRepos.noLinks(),
                    Scopes.ignoreVisibility());
        }

        TaskLinkApplicationService taskLinkService() {
            return new TaskLinkApplicationService(linkRepo, krRepo, taskGateway,
                    objRepo, resolver, OkrTestPlanRepos.noPlans(), objectiveService());
        }

        /**
         * 真实的目标服务（六档判据）。
         *
         * <p>20261110-chenweihua（审计 C10 延伸）：任务关联的 KR 可读性收敛成
         * 「所属目标六档可读 ⇒ KR 可读」，这里必须是<b>真服务</b>——换成
         * {@code Scopes.ignoreVisibility()} 那种桩会把「他部门目标全公司可见」这类
         * 放行分支一律判成不可读，而本类正是要锁这条分支，用桩等于假绿。
         * 协作人 / 回复用中立空桩 ⇒ participate、invited 两档恒不命中，
         * 与本类夹具（目标未设档位）下的旧三判据逐条等价，既有断言不受影响。
         */
        private ObjectiveApplicationService objectiveService() {
            return new ObjectiveApplicationService(objRepo, krRepo, cycleRepo,
                    OkrTestRelationRepos.emptyCollaborators(), OkrTestRelationRepos.emptyReplies(),
                    resolver, new OkrTestChangeRecorder().recorder());
        }

        /**
         * 造一组「他部门目标（company 档）⇒ 其下他部门 KR ⇒ 该 KR 挂了一条共享任务」的数据，
         * 返回那条 KR 的 id。
         *
         * <p>目标所在部门（DEPT_B）与负责人（999）都不在我的可见范围，档位却是全公司可见：
         * 重构前任务关联只认「KR 部门 / KR 负责人」两条，这条链路会误报无权。
         */
        Long companyObjectiveKrWithTask() {
            objRepo.store(obj(302L, DEPT_B, 999L)
                    .setVisibility(ObjectiveVisibilityEnum.COMPANY.getCode()));
            krRepo.store(kr(503L, 302L, DEPT_B, 999L));
            linkRepo.store(link(14L, 503L, SHARED_TASK_ID));
            return 503L;
        }

        MidTermInterventionService interventionService() {
            return new MidTermInterventionService(cycleRepo, krRepo, changeLogRepo,
                    objRepo, resolver);
        }

        private static FeOkrObjective obj(Long id, Long deptId, Long ownerId) {
            return new FeOkrObjective().setId(id).setCycleId(CYCLE).setTitle("目标-" + id)
                    .setOwnerId(ownerId).setDeptId(deptId).setLevel(1).setDelFlag("0");
        }

        private static FeOkrKeyResult kr(Long id, Long objectiveId, Long deptId, Long ownerId) {
            return new FeOkrKeyResult().setId(id).setObjectiveId(objectiveId).setCycleId(CYCLE)
                    .setTitle("KR-" + id).setOwnerId(ownerId).setDeptId(deptId)
                    .setCurrentValue(new BigDecimal("40")).setTargetValue(new BigDecimal("100"))
                    .setProgress(40).setWeight(BigDecimal.ONE).setDelFlag("0");
        }

        private static FeOkrTaskLink link(Long id, Long krId, Long taskId) {
            return new FeOkrTaskLink().setId(id).setKeyResultId(krId).setTaskId(taskId)
                    .setCycleId(CYCLE).setLinkType("support").setMilestoneFlag("0")
                    .setDelFlag("0");
        }

        /** 构造一条干预决策留痕（field_name 必须是干预服务的约定值） */
        private static FeOkrChangeLog intervention(Long id, Long krId, String reason) {
            FeOkrChangeLog e = new FeOkrChangeLog();
            e.setId(id);
            e.setCycleId(CYCLE);
            e.setTargetType("key_result");
            e.setTargetId(krId);
            e.setFieldName("intervention");
            e.setAfterValue("adjust");
            e.setChangeReason(reason);
            e.setOperatorId(1L);
            e.setOperatorName("张三");
            return e;
        }
    }

    // --- 桩：只复刻检索语义，权限由被测服务施加 ---

    private static final class ObjStub implements FeOkrObjectiveRepository {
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
            return rows.stream().filter(o -> cycleId.equals(o.getCycleId())
                    && ownerId.equals(o.getOwnerId())).toList();
        }

        @Override
        public List<FeOkrObjective> selectByCycleAndDept(Long cycleId, Collection<Long> deptIds) {
            return rows.stream().filter(o -> cycleId.equals(o.getCycleId())
                    && deptIds.contains(o.getDeptId())).toList();
        }

        @Override
        public List<FeOkrObjective> selectByParentId(Long parentId) {
            return List.of();
        }

        @Override
        public PageResult<FeOkrObjective> selectPage(int pageNum, int pageSize, Long cycleId,
                                                      Long ownerId, Long deptId, String status,
                                                      String keyword,
                                                      Long scopeUserId,
                                                      java.util.Collection<Long> collaboratorObjectiveIds) {
            return PageResult.of(List.copyOf(rows), (long) rows.size(), pageNum, pageSize);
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
            return 0;
        }

        @Override
        public List<Long> selectDistinctDeptIds() {
            return List.of();
        }
    }

    private static final class KrStub implements FeOkrKeyResultRepository {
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
        public PageResult<FeOkrKeyResult> selectPage(int pageNum, int pageSize, Long cycleId,
                                                      Long objectiveId, Long ownerId, String status,
                                                      String keyword) {
            return PageResult.of(List.copyOf(rows), (long) rows.size(), pageNum, pageSize);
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
            return 0;
        }
    }

    private static final class CheckinStub implements FeOkrCheckinRepository {
        private final List<FeOkrCheckin> rows = new ArrayList<>();

        void store(FeOkrCheckin c) {
            rows.add(c);
        }

        @Override
        public FeOkrCheckin selectById(Long id) {
            return rows.stream().filter(c -> id.equals(c.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrCheckin> selectByKeyResultId(Long keyResultId) {
            return rows.stream().filter(c -> keyResultId.equals(c.getKeyResultId())).toList();
        }

        @Override
        public FeOkrCheckin selectByKrAndWeek(Long keyResultId, Integer cycleWeek) {
            return rows.stream().filter(c -> keyResultId.equals(c.getKeyResultId())
                    && cycleWeek.equals(c.getCycleWeek())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrCheckin> selectByKeyResultIds(Collection<Long> keyResultIds) {
            return rows.stream().filter(c -> keyResultIds.contains(c.getKeyResultId())).toList();
        }

        @Override
        public List<FeOkrCheckin> selectByCycleAndWeek(Long cycleId, Integer cycleWeek) {
            return rows.stream().filter(c -> cycleId.equals(c.getCycleId())
                    && cycleWeek.equals(c.getCycleWeek())).toList();
        }

        /**
         * ⚠️ 只复刻 cycleId/keyResultId/visibleKeyResultIds 过滤，<b>不含权限判定</b>——
         * 与真实实现一致：可见集合是 {@code CheckinApplicationService} 算好后传下来的，
         * 桩这边只负责「按下推的集合过滤 + 给出与之一致的 total」。
         *
         * <p>20261110-chenweihua（审计 B4）：服务不再「取 10 万行自己 filter」，而是把可见集合
         * 下推给这里，所以桩必须实现这个条件，否则用例会因为多返回了无权行而假通过。
         * null = 不加限制；空集合 = 空页（复刻真实实现的短路）。
         */
        @Override
        public PageResult<FeOkrCheckin> selectPage(int pageNum, int pageSize, Long cycleId,
                                                    Long keyResultId, Long ownerId,
                                                    Collection<Long> visibleKeyResultIds) {
            if (visibleKeyResultIds != null && visibleKeyResultIds.isEmpty()) {
                return PageResult.of(List.of(), 0L, pageNum, pageSize);
            }
            List<FeOkrCheckin> f = rows.stream()
                    .filter(c -> cycleId == null || cycleId.equals(c.getCycleId()))
                    .filter(c -> keyResultId == null || keyResultId.equals(c.getKeyResultId()))
                    .filter(c -> visibleKeyResultIds == null || visibleKeyResultIds.contains(c.getKeyResultId()))
                    .toList();
            return PageResult.of(f, (long) f.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrCheckin checkin) {
            rows.add(checkin);
            return checkin.getId();
        }

        @Override
        public int update(FeOkrCheckin checkin) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }
    }

    private static final class LinkStub implements FeOkrTaskLinkRepository {
        private final List<FeOkrTaskLink> rows = new ArrayList<>();

        void store(FeOkrTaskLink l) {
            rows.add(l);
        }

        @Override
        public FeOkrTaskLink selectById(Long id) {
            return rows.stream().filter(l -> id.equals(l.getId())).findFirst().orElse(null);
        }

        @Override
        public List<FeOkrTaskLink> selectByKeyResultId(Long keyResultId) {
            return rows.stream().filter(l -> keyResultId.equals(l.getKeyResultId())).toList();
        }

        @Override
        public List<FeOkrTaskLink> selectByKeyResultIds(Collection<Long> keyResultIds) {
            return rows.stream().filter(l -> keyResultIds.contains(l.getKeyResultId())).toList();
        }

        @Override
        public List<FeOkrTaskLink> selectByTaskId(Long taskId) {
            return rows.stream().filter(l -> taskId.equals(l.getTaskId())).toList();
        }

        @Override
        public List<FeOkrTaskLink> selectByCycleId(Long cycleId) {
            return rows.stream().filter(l -> cycleId.equals(l.getCycleId())).toList();
        }

        @Override
        public FeOkrTaskLink selectByKrAndTask(Long keyResultId, Long taskId) {
            return rows.stream().filter(l -> keyResultId.equals(l.getKeyResultId())
                    && taskId.equals(l.getTaskId())).findFirst().orElse(null);
        }

        @Override
        public Long insert(FeOkrTaskLink link) {
            rows.add(link);
            return link.getId();
        }

        @Override
        public int update(FeOkrTaskLink link) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return 1;
        }

        @Override
        public int deleteByKrAndTask(Long keyResultId, Long taskId) {
            return 1;
        }
    }

    private static final class ChangeLogStub implements FeOkrChangeLogRepository {
        private final List<FeOkrChangeLog> rows = new ArrayList<>();

        void store(FeOkrChangeLog e) {
            rows.add(e);
        }

        @Override
        public List<FeOkrChangeLog> selectByTarget(String targetType, Long targetId) {
            return rows.stream().filter(e -> targetType.equals(e.getTargetType())
                    && targetId.equals(e.getTargetId())).toList();
        }

        @Override
        public List<FeOkrChangeLog> selectByCycleId(Long cycleId) {
            return rows.stream().filter(e -> cycleId.equals(e.getCycleId())).toList();
        }

        @Override
        public PageResult<FeOkrChangeLog> selectPage(int pageNum, int pageSize, Long cycleId,
                                                      String targetType, Long targetId,
                                                      String keyword) {
            return PageResult.of(List.copyOf(rows), (long) rows.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FeOkrChangeLog log) {
            rows.add(log);
            return log.getId();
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
            return rows.isEmpty() ? null : rows.get(0);
        }

        @Override
        public PageResult<FeOkrCycle> selectPage(int pageNum, int pageSize, String status,
                                                  String keyword) {
            return PageResult.of(List.copyOf(rows), (long) rows.size(), pageNum, pageSize);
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

    private static final class TaskStub implements OkrTaskGateway {
        private final Map<Long, OkrTaskBriefDTO> store = new java.util.HashMap<>();

        void store(Long id, String title) {
            OkrTaskBriefDTO dto = new OkrTaskBriefDTO();
            dto.setTaskId(id);
            dto.setTitle(title);
            dto.setStatus(3);
            dto.setStatusLabel("进行中");
            dto.setProgress(50);
            dto.setFinished(false);
            dto.setOverdue(false);
            store.put(id, dto);
        }

        @Override
        public Map<Long, OkrTaskBriefDTO> mapTaskBriefs(Collection<Long> taskIds) {
            Map<Long, OkrTaskBriefDTO> r = new java.util.HashMap<>();
            for (Long id : taskIds) {
                OkrTaskBriefDTO d = store.get(id);
                if (d != null) {
                    r.put(id, d);
                }
            }
            return r;
        }

        @Override
        public Map<Integer, Long> createTasksBatch(List<OkrTaskCreateCmd> cmds) {
            return Map.of();
        }

        @Override
        public int unlink(Long keyResultId, Long taskId) {
            return 0;
        }
    }
}

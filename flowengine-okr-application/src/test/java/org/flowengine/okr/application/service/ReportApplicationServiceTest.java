package org.flowengine.okr.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.entity.FeOkrReport;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.domain.repository.FeOkrReportRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * OKR 报告应用服务测试。
 *
 * <p>20261110-chenweihua：报告值得测的三件事 —— 周期归一化（不折算就拦不住重复）、
 * 同周期唯一（同一天两份日报必须被拦）、写路径的源对象可见性（否则知道 id 就能在别人
 * 私有目标下写/改/删报告）。桩件自带，不复用其它测试的仓库桩件。
 */
@Tag("dev")
@DisplayName("OKR 报告应用服务")
class ReportApplicationServiceTest {

    /** 固定用 2025 年的历史日期：任何时间跑都不会踩「不能预写未来」那条规则 */
    private static final LocalDate WED_2025_01_15 = LocalDate.of(2025, 1, 15);
    /** WED_2025_01_15 所在 ISO 周的周一 */
    private static final LocalDate MON_2025_01_13 = LocalDate.of(2025, 1, 13);
    private static final LocalDate THU_2025_01_16 = LocalDate.of(2025, 1, 16);

    private StubReportRepository reportRepo;
    private StubObjectiveRepository objectiveRepo;
    private StubKeyResultRepository krRepo;
    private ReportApplicationService service;

    @BeforeEach
    void setUp() {
        reportRepo = new StubReportRepository();
        objectiveRepo = new StubObjectiveRepository();
        krRepo = new StubKeyResultRepository();
        service = new ReportApplicationService(reportRepo, objectiveRepo, krRepo, Scopes.permissive());

        // 300 顶层目标（周期 500），301 同级目标，200 是挂在 300 下的 KR
        objectiveRepo.store(new FeOkrObjective().setId(300L).setParentId(0L).setCycleId(500L)
                .setOwnerId(1L).setDeptId(10L).setIsPublic("0").setDelFlag("0"));
        objectiveRepo.store(new FeOkrObjective().setId(301L).setParentId(0L).setCycleId(500L)
                .setOwnerId(1L).setDeptId(10L).setIsPublic("0").setDelFlag("0"));
        krRepo.store(new FeOkrKeyResult().setId(200L).setObjectiveId(300L).setCycleId(500L)
                .setOwnerId(1L).setDeptId(10L).setDelFlag("0"));
    }

    private FeOkrReport day(Long sourceId, LocalDate date) {
        return report("objective", sourceId, "day", date);
    }

    private FeOkrReport report(String sourceType, Long sourceId, String reportType, LocalDate date) {
        return new FeOkrReport().setSourceType(sourceType).setSourceId(sourceId)
                .setReportType(reportType).setPeriodStart(date).setKeepText("完成了 A");
    }

    private FeOkrReport stored(Long id) {
        return reportRepo.byId.get(id);
    }

    @Nested
    @Tag("dev")
    @DisplayName("新增报告")
    class Add {

        @Test
        @Tag("dev")
        @DisplayName("正常新增：不传状态默认落草稿，del_flag 置 0")
        void shouldInsertAsDraft() {
            Long id = service.add(day(300L, WED_2025_01_15));

            assertNotNull(id);
            FeOkrReport row = stored(id);
            assertEquals("draft", row.getStatus());
            assertEquals("0", row.getDelFlag());
            assertEquals("objective", row.getSourceType());
            assertNotNull(row.getCreateTime());
        }

        @Test
        @Tag("dev")
        @DisplayName("归属从源对象继承：调用方塞进来的 objective_id / cycle_id 一律作废")
        void shouldInheritOwnershipFromSource() {
            Long id = service.add(report("key_result", 200L, "day", WED_2025_01_15)
                    .setObjectiveId(999L).setCycleId(888L));

            FeOkrReport row = stored(id);
            assertEquals(300L, row.getObjectiveId());
            assertEquals(500L, row.getCycleId());
        }

        @Test
        @Tag("dev")
        @DisplayName("源类型大小写归一：Objective 与 objective 是同一条口径")
        void shouldNormalizeSourceTypeCasing() {
            Long id = service.add(report("Objective", 300L, "day", WED_2025_01_15));

            assertEquals("objective", stored(id).getSourceType());
            // 归一没做好的话，这两条会各占一个唯一键，同一天就能写两份日报
            assertThrows(ServiceException.class, () -> service.add(day(300L, WED_2025_01_15)));
        }

        @Test
        @Tag("dev")
        @DisplayName("报告类型白名单：季度报直接拒绝")
        void shouldRejectUnknownReportType() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(report("objective", 300L, "quarter", WED_2025_01_15)));
            assertTrue(ex.getMessage().contains("报告类型不支持"), "实际消息：" + ex.getMessage());
            assertTrue(reportRepo.rows.isEmpty());
        }

        @Test
        @Tag("dev")
        @DisplayName("归属类型白名单：报告只能挂在目标或 KR 下")
        void shouldRejectUnknownSourceType() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(report("project", 900L, "day", WED_2025_01_15)));
            assertTrue(ex.getMessage().contains("归属类型不支持"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("日/周/月报必须给出周期，复盘可以不给（按周期判重）")
        void shouldRequirePeriodExceptReview() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(report("objective", 300L, "week", null)));
            assertTrue(ex.getMessage().contains("周期不能为空"), "实际消息：" + ex.getMessage());

            assertNotNull(service.add(report("objective", 300L, "review", null)));
        }

        @Test
        @Tag("dev")
        @DisplayName("周报归一到周一、月报归一到 1 号：不折算就拦不住同周重复")
        void shouldNormalizePeriodByGranularity() {
            Long weekId = service.add(report("objective", 301L, "week", WED_2025_01_15));
            Long monthId = service.add(report("objective", 301L, "month", WED_2025_01_15));

            assertEquals(MON_2025_01_13, stored(weekId).getPeriodStart());
            assertEquals(LocalDate.of(2025, 1, 1), stored(monthId).getPeriodStart());

            // 同周换个日子再写，撞的是归一化后的同一个锚点
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(report("objective", 301L, "week", THU_2025_01_16)));
            assertTrue(ex.getMessage().contains("周报"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("不能预写未来周期的报告")
        void shouldRejectFuturePeriod() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(day(300L, LocalDate.now().plusDays(1))));
            assertTrue(ex.getMessage().contains("不能预写未来"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("同对象同类型同周期只允许一份：同一天两份日报必须被拦")
        void shouldRejectDuplicateSamePeriod() {
            service.add(day(300L, WED_2025_01_15));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(day(300L, WED_2025_01_15)));
            assertTrue(ex.getMessage().contains("已有日报"), "实际消息：" + ex.getMessage());
            assertEquals(1, reportRepo.rows.size());
        }

        @Test
        @Tag("dev")
        @DisplayName("同一天写日报又写周报是两回事，不互相占坑")
        void shouldAllowDifferentTypeSamePeriod() {
            assertNotNull(service.add(day(300L, WED_2025_01_15)));
            assertNotNull(service.add(report("objective", 300L, "week", WED_2025_01_15)));
            assertEquals(2, reportRepo.rows.size());
        }

        @Test
        @Tag("dev")
        @DisplayName("复盘按周期判重而不是按成文日期：换个日期重写拦得住")
        void shouldRejectSecondReviewInSameCycle() {
            service.add(report("objective", 300L, "review", MON_2025_01_13));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(report("objective", 300L, "review", THU_2025_01_16)));
            assertTrue(ex.getMessage().contains("已有复盘"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("软删掉的报告不占周期坑：唯一约束只认未删除的行")
        void shouldReAddAfterRemove() {
            Long id = service.add(day(300L, WED_2025_01_15));
            service.remove(id);

            assertNotNull(service.add(day(300L, WED_2025_01_15)));
            assertEquals(2, reportRepo.rows.size());
            assertEquals(1, service.listBySource("objective", 300L).size());
        }

        @Test
        @Tag("dev")
        @DisplayName("源对象不存在：说成不存在，不伪装成越权")
        void shouldRejectMissingSource() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(day(999L, WED_2025_01_15)));
            assertTrue(ex.getMessage().contains("不存在"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("源对象超出可见范围：知道 id 也不能往别人私有目标下写报告")
        void shouldRejectInvisibleSource() {
            // 300 属于 user 1 / dept 10，当前身份换成 999 且档位是 SELF
            ReportApplicationService other = new ReportApplicationService(
                    reportRepo, objectiveRepo, krRepo, Scopes.forUser(999L));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> other.add(day(300L, WED_2025_01_15)));
            assertTrue(ex.getMessage().contains("可见范围"), "实际消息：" + ex.getMessage());
            assertTrue(reportRepo.rows.isEmpty());
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("修改报告")
    class Update {

        @Test
        @Tag("dev")
        @DisplayName("正文整段覆盖：传 null 就是把那段清空")
        void shouldOverwriteSectionsIncludingNulls() {
            Long id = service.add(day(300L, WED_2025_01_15)
                    .setProblemText("有点问题").setPlanText("下周继续"));

            service.update(id, new FeOkrReport().setPeriodStart(WED_2025_01_15));

            assertNull(stored(id).getKeepText(), "没给正文就是清空，不能留着旧内容");
            assertNull(stored(id).getProblemText());
        }

        @Test
        @Tag("dev")
        @DisplayName("不传周期就是不改周期：复盘的成文日期不能被空值兜底挪到今天")
        void shouldKeepPeriodWhenNotSent() {
            Long id = service.add(report("objective", 300L, "review", MON_2025_01_13));

            service.update(id, new FeOkrReport().setKeepText("补一句"));

            assertEquals(MON_2025_01_13, stored(id).getPeriodStart());
        }

        @Test
        @Tag("dev")
        @DisplayName("换周期撞到已占用的周期必须被拦")
        void shouldRejectMoveToOccupiedPeriod() {
            service.add(day(300L, WED_2025_01_15));
            Long other = service.add(day(300L, THU_2025_01_16));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.update(other, new FeOkrReport().setPeriodStart(WED_2025_01_15)));
            assertTrue(ex.getMessage().contains("已有日报"), "实际消息：" + ex.getMessage());
            assertEquals(THU_2025_01_16, stored(other).getPeriodStart(), "被拦下时不能已经改掉周期");
        }

        @Test
        @Tag("dev")
        @DisplayName("周期没动就不必重新判重：同一条自己不算占用")
        void shouldNotConflictWithItself() {
            Long id = service.add(day(300L, WED_2025_01_15));

            service.update(id, day(300L, WED_2025_01_15).setTryText("换个写法"));

            assertEquals("换个写法", stored(id).getTryText());
        }

        @Test
        @Tag("dev")
        @DisplayName("已提交的报告改内容后仍是已提交：不能悄悄退回草稿")
        void shouldKeepSubmittedStatus() {
            Long id = service.add(day(300L, WED_2025_01_15));
            service.submit(id);

            service.update(id, day(300L, WED_2025_01_15).setPlanText("补一句"));

            assertEquals("submitted", stored(id).getStatus());
        }

        @Test
        @Tag("dev")
        @DisplayName("改不存在的报告必须拒绝")
        void shouldRejectMissingReport() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.update(12345L, day(300L, WED_2025_01_15)));
            assertTrue(ex.getMessage().contains("不存在"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("源对象不可见时不能改它下面的报告")
        void shouldRejectUpdateInvisibleSource() {
            Long id = service.add(day(300L, WED_2025_01_15));
            ReportApplicationService other = new ReportApplicationService(
                    reportRepo, objectiveRepo, krRepo, Scopes.forUser(999L));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> other.update(id, day(300L, WED_2025_01_15).setPlanText("改掉别人的")));

            assertTrue(ex.getMessage().contains("可见范围"), "实际消息：" + ex.getMessage());
            assertNull(stored(id).getPlanText());
        }

        @Test
        @Tag("dev")
        @DisplayName("信心度白名单：非法值拒绝，空值就是没填")
        void shouldValidateConfidence() {
            Long id = service.add(day(300L, WED_2025_01_15).setConfidence("AT_RISK"));

            assertEquals("at_risk", stored(id).getConfidence());
            assertThrows(ServiceException.class,
                    () -> service.update(id, day(300L, WED_2025_01_15).setConfidence("maybe")));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("草稿提交")
    class Submit {

        @Test
        @Tag("dev")
        @DisplayName("草稿 → 已提交")
        void shouldTransitDraftToSubmitted() {
            Long id = service.add(day(300L, WED_2025_01_15));

            service.submit(id);

            assertEquals("submitted", stored(id).getStatus());
        }

        @Test
        @Tag("dev")
        @DisplayName("新增时一步提交：不逼用户先存草稿再点提交")
        void shouldAllowSubmitOnAdd() {
            Long id = service.add(day(300L, WED_2025_01_15).setStatus("SUBMITTED"));

            assertEquals("submitted", stored(id).getStatus());
        }

        @Test
        @Tag("dev")
        @DisplayName("重复提交拒绝：静默幂等会让前端漏掉「这份早交过了」")
        void shouldRejectRepeatSubmit() {
            Long id = service.add(day(300L, WED_2025_01_15).setStatus("submitted"));

            ServiceException ex = assertThrows(ServiceException.class, () -> service.submit(id));
            assertTrue(ex.getMessage().contains("无需重复提交"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("非法状态白名单：不存在的状态不能落库")
        void shouldRejectUnknownStatus() {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.add(day(300L, WED_2025_01_15).setStatus("archived")));
            assertTrue(ex.getMessage().contains("报告状态不支持"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("提交不存在的报告必须拒绝")
        void shouldRejectSubmitMissing() {
            assertThrows(ServiceException.class, () -> service.submit(12345L));
        }
    }

    @Nested
    @Tag("dev")
    @DisplayName("查询与删除")
    class QueryAndRemove {

        @Test
        @Tag("dev")
        @DisplayName("列表按周期倒序：刚写的报告在最前面")
        void shouldListNewestFirst() {
            service.add(day(300L, WED_2025_01_15));
            service.add(day(300L, MON_2025_01_13));
            service.add(day(300L, THU_2025_01_16));

            List<FeOkrReport> list = service.listBySource("objective", 300L);

            assertEquals(3, list.size());
            assertEquals(THU_2025_01_16, list.getFirst().getPeriodStart());
            assertEquals(MON_2025_01_13, list.getLast().getPeriodStart());
        }

        @Test
        @Tag("dev")
        @DisplayName("详情与列表都按源校验可见性：读别人的目标要先有权限")
        void shouldRejectReadWhenInvisible() {
            Long id = service.add(day(300L, WED_2025_01_15));
            ReportApplicationService other = new ReportApplicationService(
                    reportRepo, objectiveRepo, krRepo, Scopes.forUser(999L));

            assertThrows(ServiceException.class, () -> other.detail(id));
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> other.listBySource("objective", 300L));
            assertTrue(ex.getMessage().contains("可见范围"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("删除不存在的报告必须拒绝")
        void shouldRejectRemoveMissing() {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.remove(12345L));
            assertTrue(ex.getMessage().contains("不存在"), "实际消息：" + ex.getMessage());
        }

        @Test
        @Tag("dev")
        @DisplayName("删除是软删：行留在表里，列表不再返回")
        void shouldSoftDelete() {
            Long id = service.add(day(300L, WED_2025_01_15));

            service.remove(id);

            assertEquals("1", stored(id).getDelFlag());
            assertTrue(service.listBySource("objective", 300L).isEmpty());
        }

        @Test
        @Tag("dev")
        @DisplayName("源对象不可见时不能删它下面的报告")
        void shouldRejectRemoveInvisibleSource() {
            Long id = service.add(day(300L, WED_2025_01_15));
            ReportApplicationService other = new ReportApplicationService(
                    reportRepo, objectiveRepo, krRepo, Scopes.forUser(999L));

            ServiceException ex = assertThrows(ServiceException.class, () -> other.remove(id));

            assertTrue(ex.getMessage().contains("可见范围"), "实际消息：" + ex.getMessage());
            assertEquals("0", stored(id).getDelFlag(), "越权删除不能真的把行标记成已删");
        }
    }

    // ==================== 桩件 ====================

    /** 内存报告表：读只认 del_flag='0'，删除是软删，判重按真实唯一索引的两条口径来。 */
    private static class StubReportRepository implements FeOkrReportRepository {
        final List<FeOkrReport> rows = new ArrayList<>();
        final Map<Long, FeOkrReport> byId = new HashMap<>();
        private long seq = 1L;

        @Override
        public FeOkrReport selectById(Long id) {
            FeOkrReport row = byId.get(id);
            return row != null && "0".equals(row.getDelFlag()) ? row : null;
        }

        @Override
        public List<FeOkrReport> selectBySource(String sourceType, Long sourceId) {
            return rows.stream()
                    .filter(r -> "0".equals(r.getDelFlag()))
                    .filter(r -> r.getSourceType().equals(sourceType) && r.getSourceId().equals(sourceId))
                    .sorted((a, b) -> b.getPeriodStart().compareTo(a.getPeriodStart()))
                    .toList();
        }

        @Override
        public boolean existsPeriod(String sourceType, Long sourceId, String reportType, LocalDate periodStart) {
            return rows.stream().anyMatch(r -> "0".equals(r.getDelFlag())
                    && r.getSourceType().equals(sourceType) && r.getSourceId().equals(sourceId)
                    && r.getReportType().equals(reportType) && r.getPeriodStart().equals(periodStart));
        }

        @Override
        public boolean existsReviewCycle(String sourceType, Long sourceId, Long cycleId) {
            return rows.stream().anyMatch(r -> "0".equals(r.getDelFlag())
                    && r.getSourceType().equals(sourceType) && r.getSourceId().equals(sourceId)
                    && "review".equals(r.getReportType()) && cycleId.equals(r.getCycleId()));
        }

        @Override
        public Long insert(FeOkrReport report) {
            report.setId(seq++);
            rows.add(report);
            byId.put(report.getId(), report);
            return report.getId();
        }

        @Override
        public int update(FeOkrReport report) {
            FeOkrReport row = byId.get(report.getId());
            if (row == null || !"0".equals(row.getDelFlag())) {
                return 0;
            }
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).getId().equals(report.getId())) {
                    rows.set(i, report);
                }
            }
            byId.put(report.getId(), report);
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            FeOkrReport row = byId.get(id);
            if (row == null || !"0".equals(row.getDelFlag())) {
                return 0;
            }
            row.setDelFlag("1");
            return 1;
        }
    }

    /** 报告只用到目标/KR 的主键读，其余方法与本测试无关。 */
    private static class StubObjectiveRepository implements FeOkrObjectiveRepository {
        final Map<Long, FeOkrObjective> byId = new HashMap<>();

        void store(FeOkrObjective objective) {
            byId.put(objective.getId(), objective);
        }

        @Override
        public FeOkrObjective selectById(Long id) {
            FeOkrObjective o = byId.get(id);
            return o != null && "0".equals(o.getDelFlag()) ? o : null;
        }

        @Override
        public List<FeOkrObjective> selectByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public List<FeOkrObjective> selectByCycleId(Long cycleId) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public List<FeOkrObjective> selectByCycleAndOwner(Long cycleId, Long ownerId) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public List<FeOkrObjective> selectByCycleAndDept(Long cycleId, Collection<Long> deptIds) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public List<FeOkrObjective> selectByParentId(Long parentId) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public PageResult<FeOkrObjective> selectPage(int pageNum, int pageSize, Long cycleId, Long ownerId,
                                                     Long deptId, String status, String keyword,
                                                     Long scopeUserId, Collection<Long> collaboratorObjectiveIds) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public Long insert(FeOkrObjective objective) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public int update(FeOkrObjective objective) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public int deleteById(Long id) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public long countByCycleAndOwner(Long cycleId, Long ownerId) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public List<Long> selectDistinctDeptIds() {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }
    }

    private static class StubKeyResultRepository implements FeOkrKeyResultRepository {
        final Map<Long, FeOkrKeyResult> byId = new HashMap<>();

        void store(FeOkrKeyResult kr) {
            byId.put(kr.getId(), kr);
        }

        @Override
        public FeOkrKeyResult selectById(Long id) {
            FeOkrKeyResult kr = byId.get(id);
            return kr != null && "0".equals(kr.getDelFlag()) ? kr : null;
        }

        @Override
        public List<FeOkrKeyResult> selectByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public List<FeOkrKeyResult> selectByObjectiveId(Long objectiveId) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public List<FeOkrKeyResult> selectByObjectiveIds(Collection<Long> objectiveIds) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public List<FeOkrKeyResult> selectByCycleId(Long cycleId) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public PageResult<FeOkrKeyResult> selectPage(int pageNum, int pageSize, Long cycleId, Long objectiveId,
                                                     Long ownerId, String status, String keyword) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public Long insert(FeOkrKeyResult keyResult) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public int update(FeOkrKeyResult keyResult) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public int deleteById(Long id) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }

        @Override
        public long countByObjectiveId(Long objectiveId) {
            throw new UnsupportedOperationException("报告测试不经过这个方法");
        }
    }
}

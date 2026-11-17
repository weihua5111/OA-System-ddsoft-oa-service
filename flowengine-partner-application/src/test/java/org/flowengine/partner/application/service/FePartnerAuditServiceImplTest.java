package org.flowengine.partner.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerAlertResolveCmd;
import org.flowengine.partner.application.cmd.PartnerAuditCompleteCmd;
import org.flowengine.partner.application.cmd.PartnerAuditFindingCmd;
import org.flowengine.partner.application.cmd.PartnerAuditPlanCmd;
import org.flowengine.partner.application.cmd.PartnerAuditVerifyCmd;
import org.flowengine.partner.application.service.impl.FePartnerAuditServiceImpl;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAuditFinding;
import org.flowengine.partner.domain.entity.FePartnerAuditPlan;
import org.flowengine.partner.domain.entity.FePartnerMonitorAlert;
import org.flowengine.partner.domain.query.FePartnerAuditFindingQuery;
import org.flowengine.partner.domain.query.FePartnerAuditPlanQuery;
import org.flowengine.partner.domain.query.FePartnerMonitorAlertQuery;
import org.flowengine.partner.domain.repository.FePartnerAuditFindingRepository;
import org.flowengine.partner.domain.repository.FePartnerAuditPlanRepository;
import org.flowengine.partner.domain.repository.FePartnerMonitorAlertRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 专项合规审计族应用服务契约口径测试（契约 05 卷 §5.7 / 附录 A.100.16，真源 demo/audit.ts）。
 * 20261116-chenweihua：钉住计划状态机、发现项四态闭环（整改期限按严重度、验证人≠责任人、退回清空整改说明）、
 * 告警 open→acknowledged→resolved、各校验外壳文案、缺省值与 trim、乐观锁冲突、读面分页归一与过滤。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerAuditServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private final FakePlanRepository planRepo = new FakePlanRepository();
    private final FakeFindingRepository findingRepo = new FakeFindingRepository();
    private final FakeAlertRepository alertRepo = new FakeAlertRepository();
    private final FePartnerAuditServiceImpl service =
            new FePartnerAuditServiceImpl(planRepo, findingRepo, alertRepo);

    // ==================== ① 审核计划 ====================

    @Test
    void 创建计划_校验外壳() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("审核计划信息不能为空",
                    assertThrows(ServiceException.class, () -> service.createPlan(null)).getMessage());
            assertEquals("审核计划被拦截：请选择伙伴；请选择审核类型；请填写审核范围；请选择计划日期；请填写审核员",
                    assertThrows(ServiceException.class,
                            () -> service.createPlan(planCmd(null, "bad", " ", " ", " "))).getMessage());
        }
    }

    @Test
    void 创建计划_缺省值与trim() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.createPlan(planCmd(1L, "onsite", " 质量体系审核 ", daysFromNow(3), " 何琳 "));
            FePartnerAuditPlan a = planRepo.selectById(id);
            assertEquals("planned", a.getStatus());
            assertEquals("onsite", a.getType());
            assertEquals("质量体系审核", a.getScope(), "scope trim");
            assertEquals("何琳", a.getAuditor(), "auditor trim");
            assertEquals(daysFromNow(3), a.getPlannedDate());
            assertEquals(1L, a.getPartnerId());
            assertTrue(a.getAuditNo().startsWith("AUD-" + LocalDate.now().getYear() + "-"), "编号前缀+年份+雪花");
            assertNull(a.getActualDate());
            assertNull(a.getScore());
            assertEquals(1, a.getVersion());
        }
    }

    @Test
    void 启动_仅待审核() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("只有待审核的计划可以启动",
                    assertThrows(ServiceException.class, () -> service.startPlan(999999L)).getMessage());
            Long inProgress = seedPlan(1L, "in_progress");
            assertEquals("只有待审核的计划可以启动",
                    assertThrows(ServiceException.class, () -> service.startPlan(inProgress)).getMessage());
            Long planned = seedPlan(1L, "planned");
            service.startPlan(planned);
            FePartnerAuditPlan a = planRepo.selectById(planned);
            assertEquals("in_progress", a.getStatus());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), a.getActualDate());
        }
    }

    @Test
    void 启动_乐观锁冲突文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long planned = seedPlan(1L, "planned");
            planRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.startPlan(planned)).getMessage());
        }
    }

    @Test
    void 完成_守卫与校验外壳() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long planned = seedPlan(1L, "planned");
            assertEquals("只有审核中的计划可以完成",
                    assertThrows(ServiceException.class,
                            () -> service.completePlan(planned, completeCmd(new BigDecimal("90"), "结论"))).getMessage());
            Long inProgress = seedPlan(1L, "in_progress");
            assertEquals("完成信息不能为空",
                    assertThrows(ServiceException.class, () -> service.completePlan(inProgress, null)).getMessage());
            assertEquals("审核完成被拦截：请填写 0–100 的审核得分；请填写审核结论",
                    assertThrows(ServiceException.class,
                            () -> service.completePlan(inProgress, completeCmd(null, " "))).getMessage());
            assertEquals("审核完成被拦截：请填写 0–100 的审核得分",
                    assertThrows(ServiceException.class,
                            () -> service.completePlan(inProgress, completeCmd(new BigDecimal("101"), "结论"))).getMessage());
        }
    }

    @Test
    void 完成_缺省值与边界() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long inProgress = seedPlan(1L, "in_progress");
            service.completePlan(inProgress, completeCmd(new BigDecimal("100"), " 体系运行有效 "));
            FePartnerAuditPlan a = planRepo.selectById(inProgress);
            assertEquals("completed", a.getStatus());
            assertEquals(0, new BigDecimal("100").compareTo(a.getScore()), "满分 100 可接受");
            assertEquals("体系运行有效", a.getConclusion(), "conclusion trim");
        }
    }

    @Test
    void 取消_守卫与原因必填() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long completed = seedPlan(1L, "completed");
            assertEquals("已完成或已取消的计划不可再取消",
                    assertThrows(ServiceException.class, () -> service.cancelPlan(completed, "原因")).getMessage());
            Long cancelled = seedPlan(1L, "cancelled");
            assertEquals("已完成或已取消的计划不可再取消",
                    assertThrows(ServiceException.class, () -> service.cancelPlan(cancelled, "原因")).getMessage());
            Long planned = seedPlan(1L, "planned");
            assertEquals("请填写取消原因",
                    assertThrows(ServiceException.class, () -> service.cancelPlan(planned, " ")).getMessage());
            service.cancelPlan(planned, " 伙伴冻结 ");
            FePartnerAuditPlan a = planRepo.selectById(planned);
            assertEquals("cancelled", a.getStatus());
            assertEquals("伙伴冻结", a.getCancelReason(), "cancelReason trim");
        }
    }

    // ==================== ② 发现项整改闭环 ====================

    @Test
    void 登记发现项_校验外壳() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("发现项信息不能为空",
                    assertThrows(ServiceException.class, () -> service.createFinding(null)).getMessage());
            assertEquals("发现项登记被拦截：请选择所属审核；请选择发现项严重度；请选择发现项分类；请填写发现项描述；请填写整改责任人",
                    assertThrows(ServiceException.class,
                            () -> service.createFinding(findingCmd(null, "bad", "bad", " ", " "))).getMessage());
        }
    }

    @Test
    void 登记发现项_所属审核不存在() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("发现项登记被拦截：请选择所属审核",
                    assertThrows(ServiceException.class,
                            () -> service.createFinding(findingCmd(999999L, "major", "quality", "描述", "周敏"))).getMessage());
        }
    }

    @Test
    void 登记发现项_整改期限按严重度() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long auditId = seedPlan(88L, "in_progress");
            String majorMsg = service.createFinding(findingCmd(auditId, "major", "process", " 炉温不均 ", " 周敏 "));
            assertEquals("发现项已登记，整改期限 30 天", majorMsg);
            assertEquals("发现项已登记，整改期限 60 天",
                    service.createFinding(findingCmd(auditId, "minor", "quality", "描述", "周敏")));
            assertEquals("发现项已登记，整改期限 90 天",
                    service.createFinding(findingCmd(auditId, "observation", "environment", "描述", "周敏")));

            List<FePartnerAuditFinding> all = findingRepo.selectPage(1, 10, new FePartnerAuditFindingQuery()).getRows();
            FePartnerAuditFinding major = all.stream().filter(f -> "major".equals(f.getSeverity())).findFirst().orElseThrow();
            assertEquals("open", major.getStatus());
            assertEquals(88L, major.getPartnerId(), "partnerId 借父审核派生");
            assertEquals(auditId, major.getAuditId());
            assertEquals("炉温不均", major.getDescription(), "description trim");
            assertEquals("周敏", major.getOwner(), "owner trim");
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), major.getOpenedAt());
            assertEquals(daysFromNow(30), major.getDueDate(), "重大整改期限 30 天");
            assertTrue(major.getFindingNo().startsWith("FND-" + LocalDate.now().getYear() + "-"));
            assertEquals(1, major.getVersion());
            FePartnerAuditFinding minor = all.stream().filter(f -> "minor".equals(f.getSeverity())).findFirst().orElseThrow();
            assertEquals(daysFromNow(60), minor.getDueDate());
            FePartnerAuditFinding obs = all.stream().filter(f -> "observation".equals(f.getSeverity())).findFirst().orElseThrow();
            assertEquals(daysFromNow(90), obs.getDueDate());
        }
    }

    @Test
    void 整改_仅待整改与说明必填() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long rectifying = seedFinding(1L, 1L, "rectifying", "周敏", "旧措施");
            assertEquals("只有待整改的发现项可以提交整改",
                    assertThrows(ServiceException.class, () -> service.rectifyFinding(rectifying, "措施")).getMessage());
            Long open = seedFinding(1L, 1L, "open", "周敏", null);
            assertEquals("请填写整改措施说明",
                    assertThrows(ServiceException.class, () -> service.rectifyFinding(open, " ")).getMessage());
            service.rectifyFinding(open, " 已补建台账 ");
            FePartnerAuditFinding f = findingRepo.selectById(open);
            assertEquals("rectifying", f.getStatus());
            assertEquals("已补建台账", f.getRectifyNote(), "rectifyNote trim");
        }
    }

    @Test
    void 整改_乐观锁冲突文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long open = seedFinding(1L, 1L, "open", "周敏", null);
            findingRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.rectifyFinding(open, "措施")).getMessage());
        }
    }

    @Test
    void 验证_守卫序与不相容职务分离() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long open = seedFinding(1L, 1L, "open", "周敏", null);
            assertEquals("只有整改中的发现项可以验证",
                    assertThrows(ServiceException.class,
                            () -> service.verifyFinding(open, verifyCmd("何琳", true))).getMessage());
            Long rectifying = seedFinding(1L, 1L, "rectifying", "周敏", "措施");
            assertEquals("验证信息不能为空",
                    assertThrows(ServiceException.class, () -> service.verifyFinding(rectifying, null)).getMessage());
            assertEquals("验证被拦截：请填写验证人；请选择验证结论",
                    assertThrows(ServiceException.class,
                            () -> service.verifyFinding(rectifying, verifyCmd(" ", null))).getMessage());
            assertEquals("验证被拦截：验证人不能与整改责任人相同（不相容职务分离）",
                    assertThrows(ServiceException.class,
                            () -> service.verifyFinding(rectifying, verifyCmd("周敏", true))).getMessage());
        }
    }

    @Test
    void 验证_通过置已验证() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long rectifying = seedFinding(1L, 1L, "rectifying", "周敏", "措施");
            service.verifyFinding(rectifying, verifyCmd(" 何琳 ", true));
            FePartnerAuditFinding f = findingRepo.selectById(rectifying);
            assertEquals("verified", f.getStatus());
            assertEquals("何琳", f.getVerifier(), "verifier trim");
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), f.getVerifiedAt());
        }
    }

    @Test
    void 验证_未通过退回整改清空说明() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long rectifying = seedFinding(1L, 1L, "rectifying", "周敏", "已补建台账");
            service.verifyFinding(rectifying, verifyCmd("何琳", false));
            FePartnerAuditFinding f = findingRepo.selectById(rectifying);
            assertEquals("open", f.getStatus(), "退回待整改");
            assertNull(f.getRectifyNote(), "退回清空整改措施说明");
        }
    }

    @Test
    void 关闭_仅已验证() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long rectifying = seedFinding(1L, 1L, "rectifying", "周敏", "措施");
            assertEquals("只有已验证的发现项可以关闭",
                    assertThrows(ServiceException.class, () -> service.closeFinding(rectifying)).getMessage());
            Long verified = seedFinding(1L, 1L, "verified", "周敏", "措施");
            service.closeFinding(verified);
            FePartnerAuditFinding f = findingRepo.selectById(verified);
            assertEquals("closed", f.getStatus());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), f.getClosedAt());
        }
    }

    // ==================== ③ 监控告警 ====================

    @Test
    void 认领_仅待处理与认领人必填() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long acknowledged = seedAlert(1L, "acknowledged", "许静");
            assertEquals("只有待处理的告警可以认领",
                    assertThrows(ServiceException.class, () -> service.acknowledgeAlert(acknowledged, "何琳")).getMessage());
            Long open = seedAlert(1L, "open", null);
            assertEquals("请填写认领人",
                    assertThrows(ServiceException.class, () -> service.acknowledgeAlert(open, " ")).getMessage());
            service.acknowledgeAlert(open, " 许静 ");
            FePartnerMonitorAlert a = alertRepo.selectById(open);
            assertEquals("acknowledged", a.getStatus());
            assertEquals("许静", a.getHandler(), "handler trim");
        }
    }

    @Test
    void 解除_守卫与校验外壳() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long resolved = seedAlert(1L, "resolved", "何琳");
            assertEquals("已解除的告警不可重复处理",
                    assertThrows(ServiceException.class,
                            () -> service.resolveAlert(resolved, resolveCmd("何琳", "说明"))).getMessage());
            Long open = seedAlert(1L, "open", null);
            assertEquals("解除信息不能为空",
                    assertThrows(ServiceException.class, () -> service.resolveAlert(open, null)).getMessage());
            assertEquals("告警解除被拦截：请填写处理人；请填写解除说明",
                    assertThrows(ServiceException.class,
                            () -> service.resolveAlert(open, resolveCmd(" ", " "))).getMessage());
        }
    }

    @Test
    void 解除_缺省值与已认领可直接解除() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long open = seedAlert(1L, "open", null);
            service.resolveAlert(open, resolveCmd(" 何琳 ", " 已加装记录仪 "));
            FePartnerMonitorAlert a = alertRepo.selectById(open);
            assertEquals("resolved", a.getStatus());
            assertEquals("何琳", a.getHandler(), "handler trim");
            assertEquals("已加装记录仪", a.getResolveNote(), "resolveNote trim");
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), a.getResolvedAt());

            Long acknowledged = seedAlert(1L, "acknowledged", "许静");
            service.resolveAlert(acknowledged, resolveCmd("何琳", "说明"));
            assertEquals("resolved", alertRepo.selectById(acknowledged).getStatus(), "已认领可直接解除");
        }
    }

    @Test
    void 解除_乐观锁冲突文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long open = seedAlert(1L, "open", null);
            alertRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class,
                            () -> service.resolveAlert(open, resolveCmd("何琳", "说明"))).getMessage());
        }
    }

    // ==================== ④ 读面分页归一与过滤 ====================

    @Test
    void 列表_分页归一与伙伴过滤() {
        seedPlan(1L, "planned");
        seedPlan(1L, "completed");
        seedPlan(2L, "planned");
        seedFinding(1L, 1L, "open", "周敏", null);
        seedFinding(2L, 2L, "open", "周敏", null);
        seedAlert(1L, "open", null);
        seedAlert(2L, "open", null);

        FePartnerAuditPlanQuery pq = new FePartnerAuditPlanQuery().setPartnerId(1L);
        PageResult<FePartnerAuditPlan> plans = service.pagePlan(1, 10, pq);
        assertEquals(2L, plans.getTotal());
        assertTrue(plans.getRows().stream().allMatch(a -> Long.valueOf(1L).equals(a.getPartnerId())));

        service.pagePlan(0, 0, null);
        assertEquals(1, planRepo.lastPageNum, "pageNum≤0 归一 1");
        assertEquals(10, planRepo.lastPageSize, "pageSize≤0 缺省 10");
        service.pagePlan(2, 9999, null);
        assertEquals(500, planRepo.lastPageSize, "pageSize 上限 500");
        assertEquals(3L, service.pagePlan(1, 10, null).getTotal(), "partnerId 空不裁剪");

        FePartnerAuditFindingQuery fq = new FePartnerAuditFindingQuery().setPartnerId(2L);
        assertEquals(1L, service.pageFinding(1, 10, fq).getTotal());
        service.pageFinding(0, 0, null);
        assertEquals(1, findingRepo.lastPageNum);
        assertEquals(10, findingRepo.lastPageSize);

        FePartnerMonitorAlertQuery aq = new FePartnerMonitorAlertQuery().setStatus("open");
        assertEquals(2L, service.pageAlert(1, 10, aq).getTotal());
        service.pageAlert(0, 0, null);
        assertEquals(1, alertRepo.lastPageNum);
        assertEquals(10, alertRepo.lastPageSize);
    }

    // ==================== 测试辅助 ====================

    private static MockedStatic<LoginHelper> loginAs() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }

    private static PartnerAuditPlanCmd planCmd(Long partnerId, String type, String scope, String plannedDate, String auditor) {
        PartnerAuditPlanCmd cmd = new PartnerAuditPlanCmd();
        cmd.setPartnerId(partnerId);
        cmd.setType(type);
        cmd.setScope(scope);
        cmd.setPlannedDate(plannedDate);
        cmd.setAuditor(auditor);
        return cmd;
    }

    private static PartnerAuditCompleteCmd completeCmd(BigDecimal score, String conclusion) {
        PartnerAuditCompleteCmd cmd = new PartnerAuditCompleteCmd();
        cmd.setScore(score);
        cmd.setConclusion(conclusion);
        return cmd;
    }

    private static PartnerAuditFindingCmd findingCmd(Long auditId, String severity, String category, String description, String owner) {
        PartnerAuditFindingCmd cmd = new PartnerAuditFindingCmd();
        cmd.setAuditId(auditId);
        cmd.setSeverity(severity);
        cmd.setCategory(category);
        cmd.setDescription(description);
        cmd.setOwner(owner);
        return cmd;
    }

    private static PartnerAuditVerifyCmd verifyCmd(String verifier, Boolean pass) {
        PartnerAuditVerifyCmd cmd = new PartnerAuditVerifyCmd();
        cmd.setVerifier(verifier);
        cmd.setPass(pass);
        return cmd;
    }

    private static PartnerAlertResolveCmd resolveCmd(String handler, String note) {
        PartnerAlertResolveCmd cmd = new PartnerAlertResolveCmd();
        cmd.setHandler(handler);
        cmd.setNote(note);
        return cmd;
    }

    private static String daysFromNow(long days) {
        return PortalTradeCalc.formatDate(LocalDate.now().plusDays(days));
    }

    private Long seedPlan(Long partnerId, String status) {
        FePartnerAuditPlan a = new FePartnerAuditPlan();
        a.setAuditNo("AUD-SEED");
        a.setPartnerId(partnerId);
        a.setType("onsite");
        a.setScope("种子范围");
        a.setPlannedDate(daysFromNow(1));
        a.setAuditor("何琳");
        a.setStatus(status);
        a.setVersion(1);
        a.setDelFlag("0");
        return planRepo.insert(a);
    }

    private Long seedFinding(Long auditId, Long partnerId, String status, String owner, String rectifyNote) {
        FePartnerAuditFinding f = new FePartnerAuditFinding();
        f.setFindingNo("FND-SEED");
        f.setAuditId(auditId);
        f.setPartnerId(partnerId);
        f.setSeverity("major");
        f.setCategory("quality");
        f.setDescription("种子描述");
        f.setStatus(status);
        f.setOwner(owner);
        f.setOpenedAt(daysFromNow(-1));
        f.setDueDate(daysFromNow(29));
        f.setRectifyNote(rectifyNote);
        f.setVersion(1);
        f.setDelFlag("0");
        return findingRepo.insert(f);
    }

    private Long seedAlert(Long partnerId, String status, String handler) {
        FePartnerMonitorAlert a = new FePartnerMonitorAlert();
        a.setPartnerId(partnerId);
        a.setSource("kyb");
        a.setLevel("high");
        a.setTitle("种子告警");
        a.setDetail("种子详情");
        a.setStatus(status);
        a.setTriggeredAt(daysFromNow(-1));
        a.setHandler(handler);
        a.setVersion(1);
        a.setDelFlag("0");
        return alertRepo.insert(a);
    }

    // ==================== fake 仓储 ====================

    private static final class FakePlanRepository implements FePartnerAuditPlanRepository {
        private final Map<Long, FePartnerAuditPlan> rows = new LinkedHashMap<>();
        private long idSeq = 6300L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;

        private List<FePartnerAuditPlan> alive() {
            return rows.values().stream().filter(a -> !"1".equals(a.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerAuditPlan> selectPage(int pageNum, int pageSize, FePartnerAuditPlanQuery query) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            List<FePartnerAuditPlan> list = alive().stream()
                    .filter(a -> query.getPartnerId() == null || query.getPartnerId().equals(a.getPartnerId()))
                    .filter(a -> query.getStatus() == null || query.getStatus().equals(a.getStatus()))
                    .filter(a -> query.getType() == null || query.getType().equals(a.getType()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerAuditPlan selectById(Long id) {
            FePartnerAuditPlan stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : copy(stored);
        }

        @Override
        public Long insert(FePartnerAuditPlan entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerAuditPlan entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerAuditPlan stored = rows.get(entity.getId());
            if (stored == null || !stored.getVersion().equals(entity.getVersion())) {
                return 0;
            }
            entity.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), copy(entity));
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int n = 0;
            for (Long id : ids) {
                FePartnerAuditPlan a = rows.get(id);
                if (a != null && !"1".equals(a.getDelFlag())) {
                    a.setDelFlag("1");
                    n++;
                }
            }
            return n;
        }

        private static FePartnerAuditPlan copy(FePartnerAuditPlan s) {
            FePartnerAuditPlan d = new FePartnerAuditPlan();
            d.setId(s.getId());
            d.setAuditNo(s.getAuditNo());
            d.setPartnerId(s.getPartnerId());
            d.setType(s.getType());
            d.setScope(s.getScope());
            d.setPlannedDate(s.getPlannedDate());
            d.setActualDate(s.getActualDate());
            d.setAuditor(s.getAuditor());
            d.setStatus(s.getStatus());
            d.setScore(s.getScore());
            d.setConclusion(s.getConclusion());
            d.setCancelReason(s.getCancelReason());
            d.setVersion(s.getVersion());
            d.setDelFlag(s.getDelFlag());
            return d;
        }
    }

    private static final class FakeFindingRepository implements FePartnerAuditFindingRepository {
        private final Map<Long, FePartnerAuditFinding> rows = new LinkedHashMap<>();
        private long idSeq = 6400L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;

        private List<FePartnerAuditFinding> alive() {
            return rows.values().stream().filter(f -> !"1".equals(f.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerAuditFinding> selectPage(int pageNum, int pageSize, FePartnerAuditFindingQuery query) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            List<FePartnerAuditFinding> list = alive().stream()
                    .filter(f -> query.getAuditId() == null || query.getAuditId().equals(f.getAuditId()))
                    .filter(f -> query.getPartnerId() == null || query.getPartnerId().equals(f.getPartnerId()))
                    .filter(f -> query.getStatus() == null || query.getStatus().equals(f.getStatus()))
                    .filter(f -> query.getSeverity() == null || query.getSeverity().equals(f.getSeverity()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerAuditFinding selectById(Long id) {
            FePartnerAuditFinding stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : copy(stored);
        }

        @Override
        public Long insert(FePartnerAuditFinding entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerAuditFinding entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerAuditFinding stored = rows.get(entity.getId());
            if (stored == null || !stored.getVersion().equals(entity.getVersion())) {
                return 0;
            }
            entity.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), copy(entity));
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int n = 0;
            for (Long id : ids) {
                FePartnerAuditFinding f = rows.get(id);
                if (f != null && !"1".equals(f.getDelFlag())) {
                    f.setDelFlag("1");
                    n++;
                }
            }
            return n;
        }

        private static FePartnerAuditFinding copy(FePartnerAuditFinding s) {
            FePartnerAuditFinding d = new FePartnerAuditFinding();
            d.setId(s.getId());
            d.setFindingNo(s.getFindingNo());
            d.setAuditId(s.getAuditId());
            d.setPartnerId(s.getPartnerId());
            d.setSeverity(s.getSeverity());
            d.setCategory(s.getCategory());
            d.setDescription(s.getDescription());
            d.setStatus(s.getStatus());
            d.setOwner(s.getOwner());
            d.setOpenedAt(s.getOpenedAt());
            d.setDueDate(s.getDueDate());
            d.setRectifyNote(s.getRectifyNote());
            d.setVerifier(s.getVerifier());
            d.setVerifiedAt(s.getVerifiedAt());
            d.setClosedAt(s.getClosedAt());
            d.setVersion(s.getVersion());
            d.setDelFlag(s.getDelFlag());
            return d;
        }
    }

    private static final class FakeAlertRepository implements FePartnerMonitorAlertRepository {
        private final Map<Long, FePartnerMonitorAlert> rows = new LinkedHashMap<>();
        private long idSeq = 6500L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;

        private List<FePartnerMonitorAlert> alive() {
            return rows.values().stream().filter(a -> !"1".equals(a.getDelFlag())).collect(Collectors.toList());
        }

        Long insert(FePartnerMonitorAlert entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public PageResult<FePartnerMonitorAlert> selectPage(int pageNum, int pageSize, FePartnerMonitorAlertQuery query) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            List<FePartnerMonitorAlert> list = alive().stream()
                    .filter(a -> query.getPartnerId() == null || query.getPartnerId().equals(a.getPartnerId()))
                    .filter(a -> query.getStatus() == null || query.getStatus().equals(a.getStatus()))
                    .filter(a -> query.getLevel() == null || query.getLevel().equals(a.getLevel()))
                    .filter(a -> query.getSource() == null || query.getSource().equals(a.getSource()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerMonitorAlert selectById(Long id) {
            FePartnerMonitorAlert stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : copy(stored);
        }

        @Override
        public int update(FePartnerMonitorAlert entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerMonitorAlert stored = rows.get(entity.getId());
            if (stored == null || !stored.getVersion().equals(entity.getVersion())) {
                return 0;
            }
            entity.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), copy(entity));
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int n = 0;
            for (Long id : ids) {
                FePartnerMonitorAlert a = rows.get(id);
                if (a != null && !"1".equals(a.getDelFlag())) {
                    a.setDelFlag("1");
                    n++;
                }
            }
            return n;
        }

        private static FePartnerMonitorAlert copy(FePartnerMonitorAlert s) {
            FePartnerMonitorAlert d = new FePartnerMonitorAlert();
            d.setId(s.getId());
            d.setPartnerId(s.getPartnerId());
            d.setSource(s.getSource());
            d.setLevel(s.getLevel());
            d.setTitle(s.getTitle());
            d.setDetail(s.getDetail());
            d.setStatus(s.getStatus());
            d.setTriggeredAt(s.getTriggeredAt());
            d.setHandler(s.getHandler());
            d.setResolveNote(s.getResolveNote());
            d.setResolvedAt(s.getResolvedAt());
            d.setVersion(s.getVersion());
            d.setDelFlag(s.getDelFlag());
            return d;
        }
    }
}
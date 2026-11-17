package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerQuotaAdjustCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaFreezeCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaOccupyCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaReleaseCmd;
import org.flowengine.partner.application.dto.PartnerQuotaIssueVO;
import org.flowengine.partner.application.dto.PartnerQuotaMetricsVO;
import org.flowengine.partner.application.service.impl.FePartnerQuotaServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAuthorization;
import org.flowengine.partner.domain.entity.FePartnerQuota;
import org.flowengine.partner.domain.entity.FePartnerQuotaChangeLog;
import org.flowengine.partner.domain.entity.FePartnerQuotaUsage;
import org.flowengine.partner.domain.query.FePartnerAuthorizationQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.query.FePartnerQuotaQuery;
import org.flowengine.partner.domain.repository.FePartnerAuthorizationRepository;
import org.flowengine.partner.domain.repository.FePartnerQuotaChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerQuotaRepository;
import org.flowengine.partner.domain.repository.FePartnerQuotaUsageRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Year;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 提货配额 X2 应用服务契约口径测试（契约 04 卷 §4.6，demo quota.ts 同源，company 档）。
 * 钉住新建守卫序与四维/编号查重、占用双闸（授信为 0 不拦）与问题收集外壳、
 * quotaId+orderNo 幂等位置、释放必填原因、调整/冻结留痕、PUT 保守字段集、KPI 与异常结论。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerQuotaServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "配额不存在或已删除";
    private static final String ACTION_NOT_FOUND = "配额不存在";

    private final FakeQuotaRepository quotaRepo = new FakeQuotaRepository();
    private final FakeUsageRepository usageRepo = new FakeUsageRepository();
    private final FakeChangeLogRepository changeLogRepo = new FakeChangeLogRepository();
    private final FakeAuthorizationRepository authRepo = new FakeAuthorizationRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerQuotaServiceImpl service = new FePartnerQuotaServiceImpl(
            quotaRepo, usageRepo, changeLogRepo, authRepo, partnerRepo);

    @Test
    void 新建_守卫序与问题收集() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("配额信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("新建配额被拦截：请选择提货伙伴；请选择提货区域；请选择提货产品线；请选择提货期间；配额上限不能为负数",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerQuotaCmd())).getMessage());

            PartnerQuotaCmd badPeriod = quotaCmd(101L, "华东", "A 线", "202611", "100");
            assertEquals("新建配额被拦截：提货期间格式应为 YYYY-MM",
                    assertThrows(ServiceException.class, () -> service.create(badPeriod)).getMessage());
            PartnerQuotaCmd negative = quotaCmd(101L, "华东", "A 线", "2026-11", "-1");
            assertEquals("新建配额被拦截：配额上限不能为负数",
                    assertThrows(ServiceException.class, () -> service.create(negative)).getMessage());
        }
    }

    @Test
    void 新建_四维查重与编号查重() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            PartnerQuotaCmd cmd = quotaCmd(101L, "华东", "A 线", "2026-11", "100");
            cmd.setQuotaNo("QUA-TEST-0001");
            service.create(cmd);
            assertEquals("新建配额被拦截：该伙伴在此区域、产品线、期间已有配额记录",
                    assertThrows(ServiceException.class, () -> service.create(
                            quotaCmd(101L, "华东", "A 线", "2026-11", "200"))).getMessage());
            PartnerQuotaCmd dupNo = quotaCmd(102L, "华南", "B 线", "2026-12", "100");
            dupNo.setQuotaNo("QUA-TEST-0001");
            assertEquals("新建配额被拦截：配额编号 QUA-TEST-0001 已存在",
                    assertThrows(ServiceException.class, () -> service.create(dupNo)).getMessage());
            // 不同维度可建
            assertNotNull(service.create(quotaCmd(101L, "华东", "A 线", "2026-12", "100")));
        }
    }

    @Test
    void 新建_自动编号与默认值() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            String no1 = service.create(quotaCmd(101L, "华东", "A 线", "2026-11", "100"));
            assertEquals("QUA-" + Year.now().getValue() + "-0001", no1);
            String no2 = service.create(quotaCmd(102L, "华南", "B 线", "2026-11", "200"));
            assertEquals("QUA-" + Year.now().getValue() + "-0002", no2);
            FePartnerQuota e = quotaRepo.selectByQuotaNo(no1);
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getUsedAmount()), "usedAmount 初始 0");
            assertEquals("active", e.getStatus());
            assertEquals(1, e.getVersion());
            assertEquals("测试员", e.getUpdatedBy());
            assertEquals("tester", e.getCreateBy());
            assertEquals("0", e.getDelFlag());
            assertNotNull(e.getUpdatedAt());
        }
    }

    @Test
    void 占用_存在性与幂等位置() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            PartnerQuotaOccupyCmd missing = new PartnerQuotaOccupyCmd();
            missing.setQuotaId(999999L);
            assertEquals(ACTION_NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.occupy(missing)).getMessage());
            assertEquals("占用信息不能为空",
                    assertThrows(ServiceException.class, () -> service.occupy(null)).getMessage());

            String no = service.create(quotaCmd(101L, "华东", "A 线", "2026-11", "100"));
            FePartnerQuota q = quotaRepo.selectByQuotaNo(no);
            PartnerQuotaOccupyCmd cmd = occupyCmd(q.getId(), "50", "PO-1");
            service.occupy(cmd);
            // 幂等在其余校验之前：同单号即使金额非法也先报幂等
            PartnerQuotaOccupyCmd again = occupyCmd(q.getId(), null, "PO-1");
            assertEquals("该提货单已占用配额",
                    assertThrows(ServiceException.class, () -> service.occupy(again)).getMessage());
            assertEquals(0, new BigDecimal("50").compareTo(quotaRepo.selectById(q.getId()).getUsedAmount()),
                    "不得重复累加");
        }
    }

    @Test
    void 占用_问题收集不提前返回() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            String no = service.create(quotaCmd(101L, "华东", "A 线", "2026-11", "0"));
            FePartnerQuota q = quotaRepo.selectByQuotaNo(no);
            service.freeze(freezeCmd(q.getId(), true, "管控"));
            PartnerQuotaOccupyCmd cmd = new PartnerQuotaOccupyCmd();
            cmd.setQuotaId(q.getId());
            assertEquals("占用被拦截：请填写提货单号；占用金额必须大于 0；配额已冻结，不可占用；零配额，不可提货",
                    assertThrows(ServiceException.class, () -> service.occupy(cmd)).getMessage());
        }
    }

    @Test
    void 占用_闸一超过本条上限() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            String no = service.create(quotaCmd(101L, "华东", "A 线", "2026-11", "100"));
            FePartnerQuota q = quotaRepo.selectByQuotaNo(no);
            service.occupy(occupyCmd(q.getId(), "80", "PO-1"));
            assertEquals("占用被拦截：占用后将达 110.0 万元，超过配额上限 100 万元",
                    assertThrows(ServiceException.class,
                            () -> service.occupy(occupyCmd(q.getId(), "30", "PO-2"))).getMessage());
        }
    }

    @Test
    void 占用_闸二授信联动_授信为0不拦() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            seedAuth(101L, "active", "100");
            String noA = service.create(quotaCmd(101L, "华东", "A 线", "2026-11", "500"));
            FePartnerQuota qa = quotaRepo.selectByQuotaNo(noA);
            service.occupy(occupyCmd(qa.getId(), "90", "PO-A"));
            String noB = service.create(quotaCmd(101L, "华南", "B 线", "2026-11", "500"));
            FePartnerQuota qb = quotaRepo.selectByQuotaNo(noB);
            // 闸一过（20<=500），闸二拦（90+20>100）
            assertEquals("占用被拦截：占用后将达 110.0 万元，超过该伙伴授信额度 100 万元",
                    assertThrows(ServiceException.class,
                            () -> service.occupy(occupyCmd(qb.getId(), "20", "PO-B"))).getMessage());

            // 无授信伙伴：闸二不拦（与前端一致）
            String noC = service.create(quotaCmd(102L, "华东", "A 线", "2026-11", "500"));
            FePartnerQuota qc = quotaRepo.selectByQuotaNo(noC);
            String msg = service.occupy(occupyCmd(qc.getId(), "200", "PO-C"));
            assertTrue(msg.startsWith("已占用「—」配额 200 万元"), "无主档兜底「—」：" + msg);
        }
    }

    @Test
    void 占用_成功副作用与文案() {
        partnerRepo.seed(101L, "伙伴甲");
        try (MockedStatic<LoginHelper> login = loginAs()) {
            String no = service.create(quotaCmd(101L, "华东", "A 线", "2026-11", "100"));
            FePartnerQuota q = quotaRepo.selectByQuotaNo(no);
            String msg = service.occupy(occupyCmd(q.getId(), "50.555", "PO-1"));
            assertEquals("已占用「伙伴甲」配额 50.555 万元（" + no + "）", msg);
            FePartnerQuota after = quotaRepo.selectById(q.getId());
            assertEquals(0, new BigDecimal("50.56").compareTo(after.getUsedAmount()), "scale2 回写");
            assertEquals(2, after.getVersion());
            List<FePartnerQuotaUsage> usages = usageRepo.selectByQuotaId(q.getId());
            assertEquals(1, usages.size());
            assertEquals("occupy", usages.get(0).getType());
            assertEquals("PO-1", usages.get(0).getOrderNo());
            assertEquals("测试员", usages.get(0).getOperator());
            assertNotNull(usages.get(0).getOccurAt());
        }
    }

    @Test
    void 释放_守卫序与成功副作用() {
        partnerRepo.seed(101L, "伙伴甲");
        try (MockedStatic<LoginHelper> login = loginAs()) {
            String no = service.create(quotaCmd(101L, "华东", "A 线", "2026-11", "100"));
            FePartnerQuota q = quotaRepo.selectByQuotaNo(no);
            service.occupy(occupyCmd(q.getId(), "50", "PO-1"));

            PartnerQuotaReleaseCmd empty = new PartnerQuotaReleaseCmd();
            empty.setQuotaId(q.getId());
            assertEquals("释放被拦截：请填写关联单号；请填写释放原因；释放金额必须大于 0",
                    assertThrows(ServiceException.class, () -> service.release(empty)).getMessage());
            assertEquals("释放被拦截：释放 60 万元超过已占用 50 万元",
                    assertThrows(ServiceException.class,
                            () -> service.release(releaseCmd(q.getId(), "60", "RT-1", "退货"))).getMessage());

            String msg = service.release(releaseCmd(q.getId(), "20", "RT-1", "客户退货"));
            assertEquals("已释放「伙伴甲」配额 20 万元（" + no + "）", msg);
            assertEquals(0, new BigDecimal("30").compareTo(quotaRepo.selectById(q.getId()).getUsedAmount()));
            List<FePartnerQuotaUsage> usages = usageRepo.selectByQuotaId(q.getId());
            assertEquals(2, usages.size());
            assertEquals("release", usages.get(0).getType(), "流水倒序：最新在前");
            assertEquals("客户退货", usages.get(0).getReason());
            assertEquals("释放信息不能为空",
                    assertThrows(ServiceException.class, () -> service.release(null)).getMessage());
        }
    }

    @Test
    void 调整_守卫与留痕() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            String no = service.create(quotaCmd(101L, "华东", "A 线", "2026-11", "100"));
            FePartnerQuota q = quotaRepo.selectByQuotaNo(no);
            service.occupy(occupyCmd(q.getId(), "50", "PO-1"));

            assertEquals("调整信息不能为空",
                    assertThrows(ServiceException.class, () -> service.adjust(null)).getMessage());
            assertEquals("配额上限不能为负数",
                    assertThrows(ServiceException.class,
                            () -> service.adjust(adjustCmd(q.getId(), "-1"))).getMessage());
            assertEquals("配额上限不能低于已占用 50 万元",
                    assertThrows(ServiceException.class,
                            () -> service.adjust(adjustCmd(q.getId(), "40"))).getMessage());

            String msg = service.adjust(adjustCmd(q.getId(), "300"));
            assertEquals("配额上限已调整为 300 万元", msg);
            assertEquals(0, new BigDecimal("300").compareTo(quotaRepo.selectById(q.getId()).getLimitAmount()));
            assertEquals(1, changeLogRepo.rows.size());
            FePartnerQuotaChangeLog log = changeLogRepo.rows.get(0);
            assertEquals("adjust", log.getChangeType());
            assertEquals(0, new BigDecimal("100").compareTo(log.getFromLimit()));
            assertEquals(0, new BigDecimal("300").compareTo(log.getToLimit()));
            assertEquals("测试员", log.getOperator());
        }
    }

    @Test
    void 冻结解冻_守卫与留痕() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            String no = service.create(quotaCmd(101L, "华东", "A 线", "2026-11", "100"));
            FePartnerQuota q = quotaRepo.selectByQuotaNo(no);

            assertEquals("冻结信息不能为空",
                    assertThrows(ServiceException.class, () -> service.freeze(null)).getMessage());
            PartnerQuotaFreezeCmd noFlag = new PartnerQuotaFreezeCmd();
            noFlag.setQuotaId(q.getId());
            assertEquals("冻结参数不能为空",
                    assertThrows(ServiceException.class, () -> service.freeze(noFlag)).getMessage());
            assertEquals("请填写冻结原因",
                    assertThrows(ServiceException.class,
                            () -> service.freeze(freezeCmd(q.getId(), true, " "))).getMessage());

            assertEquals("配额已冻结", service.freeze(freezeCmd(q.getId(), true, "窜货管控")));
            assertEquals("frozen", quotaRepo.selectById(q.getId()).getStatus());
            assertEquals("freeze", changeLogRepo.rows.get(0).getChangeType());
            assertEquals("窜货管控", changeLogRepo.rows.get(0).getReason());
            // 冻结后占用被拒
            assertEquals("占用被拦截：配额已冻结，不可占用",
                    assertThrows(ServiceException.class,
                            () -> service.occupy(occupyCmd(q.getId(), "10", "PO-1"))).getMessage());

            assertEquals("配额已解冻", service.freeze(freezeCmd(q.getId(), false, null)));
            assertEquals("active", quotaRepo.selectById(q.getId()).getStatus());
            assertEquals("unfreeze", changeLogRepo.rows.get(1).getChangeType());
            service.occupy(occupyCmd(q.getId(), "10", "PO-1"));

            // 过期配额不能冻结（解冻不受限）
            FePartnerQuota expired = quotaRepo.selectById(q.getId());
            expired.setStatus("expired");
            quotaRepo.forcePut(expired);
            assertEquals("该配额已过期或已结束，不能冻结",
                    assertThrows(ServiceException.class,
                            () -> service.freeze(freezeCmd(q.getId(), true, "原因"))).getMessage());
        }
    }

    @Test
    void KPI与异常结论_口径() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            seedQuota(101L, "100", "120", "active");
            seedQuota(101L, "100", "85", "active");
            seedQuota(101L, "100", "50", "active");
            seedQuota(102L, "100", "120", "frozen");
            seedQuota(103L, "0", "0", "expired");
            seedAuth(101L, "active", "400");
            seedAuth(102L, "active", "100");
            seedAuth(103L, "terminated", "999");

            PartnerQuotaMetricsVO m = service.metrics();
            assertEquals(5L, m.getTotal());
            assertEquals(3L, m.getActiveCount());
            assertEquals(1L, m.getFrozenCount());
            assertEquals(2L, m.getOverCount(), "超额不限 status");
            assertEquals(1L, m.getWarnCount(), "仅 active 且 0.8<=r<=1");
            assertEquals(0, new BigDecimal("255.0").compareTo(m.getUsedTotal()));
            assertEquals(0, new BigDecimal("300.0").compareTo(m.getLimitTotal()));
            assertEquals(0, new BigDecimal("0.8500").compareTo(m.getUsedRatio()));
            assertEquals(0, new BigDecimal("255.0").compareTo(m.getCreditUsed()), "只计 active 配额占用");
            assertEquals(0, new BigDecimal("500.0").compareTo(m.getCreditLimit()), "只计 active 授权");

            List<PartnerQuotaIssueVO> issues = service.issues();
            assertEquals(4, issues.size(), "健康配额不输出");
            assertEquals(List.of("已超额 20%"), issues.get(0).getIssues());
            assertEquals(List.of("占用率已达 85%，接近上限"), issues.get(1).getIssues());
            assertEquals(List.of("配额已冻结"), issues.get(2).getIssues());
            assertEquals(List.of("期间已过期"), issues.get(3).getIssues());
        }
    }

    @Test
    void 修改_保守字段集与守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            String no1 = service.create(quotaCmd(101L, "华东", "A 线", "2026-11", "100"));
            String no2 = service.create(quotaCmd(101L, "华南", "B 线", "2026-11", "100"));
            FePartnerQuota q1 = quotaRepo.selectByQuotaNo(no1);
            service.occupy(occupyCmd(q1.getId(), "50", "PO-1"));

            assertEquals("配额 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            PartnerQuotaCmd noVersion = new PartnerQuotaCmd();
            noVersion.setId(q1.getId());
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());

            PartnerQuotaCmd lowLimit = new PartnerQuotaCmd();
            lowLimit.setId(q1.getId());
            lowLimit.setVersion(2);
            lowLimit.setLimitAmount(new BigDecimal("40"));
            assertEquals("配额上限不能低于已占用 50 万元",
                    assertThrows(ServiceException.class, () -> service.update(lowLimit)).getMessage());

            PartnerQuotaCmd dupNo = new PartnerQuotaCmd();
            dupNo.setId(q1.getId());
            dupNo.setVersion(2);
            dupNo.setQuotaNo(no2);
            assertEquals("配额编号 " + no2 + " 已存在",
                    assertThrows(ServiceException.class, () -> service.update(dupNo)).getMessage());

            PartnerQuotaCmd dupDim = new PartnerQuotaCmd();
            dupDim.setId(q1.getId());
            dupDim.setVersion(2);
            dupDim.setRegion("华南");
            dupDim.setLine("B 线");
            assertEquals("该伙伴在此区域、产品线、期间已有配额记录",
                    assertThrows(ServiceException.class, () -> service.update(dupDim)).getMessage());

            PartnerQuotaCmd badPeriod = new PartnerQuotaCmd();
            badPeriod.setId(q1.getId());
            badPeriod.setVersion(2);
            badPeriod.setPeriod("2026-1");
            assertEquals("提货期间格式应为 YYYY-MM",
                    assertThrows(ServiceException.class, () -> service.update(badPeriod)).getMessage());

            PartnerQuotaCmd ok = new PartnerQuotaCmd();
            ok.setId(q1.getId());
            ok.setVersion(2);
            ok.setLimitAmount(new BigDecimal("200"));
            ok.setRemark("运维修正");
            service.update(ok);
            FePartnerQuota after = quotaRepo.selectById(q1.getId());
            assertEquals(0, new BigDecimal("200").compareTo(after.getLimitAmount()));
            assertEquals("运维修正", after.getRemark());
            assertEquals(3, after.getVersion());
            assertEquals(0, new BigDecimal("50").compareTo(after.getUsedAmount()), "PUT 不改 usedAmount");
            assertEquals("active", after.getStatus(), "PUT 不改 status");
            assertEquals(1, changeLogRepo.rows.size(), "上限变更写 adjust 留痕");
            assertEquals("adjust", changeLogRepo.rows.get(0).getChangeType());

            // 编号未变不查重、四维未变不查重
            PartnerQuotaCmd same = new PartnerQuotaCmd();
            same.setId(q1.getId());
            same.setVersion(3);
            same.setQuotaNo(no1);
            same.setRegion("华东");
            same.setLine("A 线");
            same.setPeriod("2026-11");
            service.update(same);
            assertEquals(4, quotaRepo.selectById(q1.getId()).getVersion());
        }
    }

    @Test
    void 详情流水删除_守卫与分页归一() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("配额 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.usage(999999L)).getMessage());
            assertEquals("请选择要删除的配额",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的配额",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            String no = service.create(quotaCmd(101L, "华东", "A 线", "2026-11", "100"));
            FePartnerQuota q = quotaRepo.selectByQuotaNo(no);
            assertNotNull(service.detail(q.getId()));
            assertTrue(service.usage(q.getId()).isEmpty());
            PageResult<FePartnerQuota> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
            assertEquals(1, capped.getTotal(), "company 档不做归属收敛");
            service.remove(List.of(q.getId()));
            assertNull(quotaRepo.selectById(q.getId()));
        }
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

    private static PartnerQuotaCmd quotaCmd(Long partnerId, String region, String line, String period, String limit) {
        PartnerQuotaCmd cmd = new PartnerQuotaCmd();
        cmd.setPartnerId(partnerId);
        cmd.setRegion(region);
        cmd.setLine(line);
        cmd.setPeriod(period);
        cmd.setLimitAmount(new BigDecimal(limit));
        return cmd;
    }

    private static PartnerQuotaOccupyCmd occupyCmd(Long quotaId, String amount, String orderNo) {
        PartnerQuotaOccupyCmd cmd = new PartnerQuotaOccupyCmd();
        cmd.setQuotaId(quotaId);
        cmd.setAmount(amount == null ? null : new BigDecimal(amount));
        cmd.setOrderNo(orderNo);
        return cmd;
    }

    private static PartnerQuotaReleaseCmd releaseCmd(Long quotaId, String amount, String orderNo, String reason) {
        PartnerQuotaReleaseCmd cmd = new PartnerQuotaReleaseCmd();
        cmd.setQuotaId(quotaId);
        cmd.setAmount(new BigDecimal(amount));
        cmd.setOrderNo(orderNo);
        cmd.setReason(reason);
        return cmd;
    }

    private static PartnerQuotaAdjustCmd adjustCmd(Long quotaId, String newLimit) {
        PartnerQuotaAdjustCmd cmd = new PartnerQuotaAdjustCmd();
        cmd.setQuotaId(quotaId);
        cmd.setNewLimit(new BigDecimal(newLimit));
        return cmd;
    }

    private static PartnerQuotaFreezeCmd freezeCmd(Long quotaId, boolean frozen, String reason) {
        PartnerQuotaFreezeCmd cmd = new PartnerQuotaFreezeCmd();
        cmd.setQuotaId(quotaId);
        cmd.setFrozen(frozen);
        cmd.setReason(reason);
        return cmd;
    }

    private void seedQuota(Long partnerId, String limit, String used, String status) {
        FePartnerQuota q = new FePartnerQuota();
        q.setQuotaNo("SEED-" + (quotaRepo.rows.size() + 1));
        q.setPartnerId(partnerId);
        q.setRegion("华东");
        q.setLine("A 线");
        q.setPeriod("2026-11");
        q.setLimitAmount(new BigDecimal(limit));
        q.setUsedAmount(new BigDecimal(used));
        q.setStatus(status);
        q.setVersion(1);
        q.setDelFlag("0");
        quotaRepo.insert(q);
    }

    private void seedAuth(Long partnerId, String status, String creditLimit) {
        FePartnerAuthorization a = new FePartnerAuthorization();
        a.setPartnerId(partnerId);
        a.setStatus(status);
        a.setCreditLimit(new BigDecimal(creditLimit));
        a.setVersion(1);
        a.setDelFlag("0");
        authRepo.insert(a);
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeQuotaRepository implements FePartnerQuotaRepository {
        private final Map<Long, FePartnerQuota> rows = new LinkedHashMap<>();
        private long idSeq = 1880L;
        boolean failNextUpdate;

        FePartnerQuota selectByQuotaNo(String quotaNo) {
            for (FePartnerQuota o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && Objects.equals(o.getQuotaNo(), quotaNo)) {
                    return copy(o);
                }
            }
            return null;
        }

        void forcePut(FePartnerQuota entity) {
            rows.put(entity.getId(), copy(entity));
        }

        private List<FePartnerQuota> alive() {
            List<FePartnerQuota> result = new ArrayList<>();
            for (FePartnerQuota o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerQuota> selectPage(int pageNum, int pageSize, FePartnerQuotaQuery query) {
            return slice(alive(), pageNum, pageSize);
        }

        @Override
        public FePartnerQuota selectById(Long id) {
            FePartnerQuota o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerQuota> selectAll() {
            return alive();
        }

        @Override
        public List<FePartnerQuota> selectByPartnerId(Long partnerId) {
            List<FePartnerQuota> result = new ArrayList<>();
            for (FePartnerQuota o : alive()) {
                if (Objects.equals(o.getPartnerId(), partnerId)) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public long countAll() {
            return alive().size();
        }

        @Override
        public long countByQuotaNo(String quotaNo) {
            long c = 0;
            for (FePartnerQuota o : alive()) {
                if (Objects.equals(o.getQuotaNo(), quotaNo)) {
                    c++;
                }
            }
            return c;
        }

        @Override
        public long countByDim(Long partnerId, String region, String line, String period) {
            long c = 0;
            for (FePartnerQuota o : alive()) {
                if (Objects.equals(o.getPartnerId(), partnerId) && Objects.equals(o.getRegion(), region)
                        && Objects.equals(o.getLine(), line) && Objects.equals(o.getPeriod(), period)) {
                    c++;
                }
            }
            return c;
        }

        @Override
        public Long insert(FePartnerQuota entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerQuota entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerQuota stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerQuota next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerQuota o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerQuota copy(FePartnerQuota s) {
            FePartnerQuota d = new FePartnerQuota();
            d.setId(s.getId());
            d.setQuotaNo(s.getQuotaNo());
            d.setPartnerId(s.getPartnerId());
            d.setRegion(s.getRegion());
            d.setLine(s.getLine());
            d.setPeriod(s.getPeriod());
            d.setLimitAmount(s.getLimitAmount());
            d.setUsedAmount(s.getUsedAmount());
            d.setStatus(s.getStatus());
            d.setUpdatedBy(s.getUpdatedBy());
            d.setUpdatedAt(s.getUpdatedAt());
            d.setVersion(s.getVersion());
            d.setRemark(s.getRemark());
            d.setDelFlag(s.getDelFlag());
            d.setTenantId(s.getTenantId());
            d.setCreateBy(s.getCreateBy());
            d.setCreateTime(s.getCreateTime());
            d.setUpdateBy(s.getUpdateBy());
            d.setUpdateTime(s.getUpdateTime());
            return d;
        }
    }

    private static final class FakeUsageRepository implements FePartnerQuotaUsageRepository {
        private final List<FePartnerQuotaUsage> rows = new ArrayList<>();
        private long idSeq = 1900L;

        @Override
        public List<FePartnerQuotaUsage> selectByQuotaId(Long quotaId) {
            List<FePartnerQuotaUsage> result = new ArrayList<>();
            for (int i = rows.size() - 1; i >= 0; i--) {
                FePartnerQuotaUsage o = rows.get(i);
                if (Objects.equals(o.getQuotaId(), quotaId) && !"1".equals(o.getDelFlag())) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public long countOccupy(Long quotaId, String orderNo) {
            long c = 0;
            for (FePartnerQuotaUsage o : rows) {
                if (Objects.equals(o.getQuotaId(), quotaId) && "occupy".equals(o.getType())
                        && Objects.equals(o.getOrderNo(), orderNo) && !"1".equals(o.getDelFlag())) {
                    c++;
                }
            }
            return c;
        }

        @Override
        public Long insert(FePartnerQuotaUsage entity) {
            entity.setId(++idSeq);
            rows.add(entity);
            return entity.getId();
        }
    }

    private static final class FakeChangeLogRepository implements FePartnerQuotaChangeLogRepository {
        private final List<FePartnerQuotaChangeLog> rows = new ArrayList<>();
        private long idSeq = 1920L;

        @Override
        public Long insert(FePartnerQuotaChangeLog entity) {
            entity.setId(++idSeq);
            rows.add(entity);
            return entity.getId();
        }
    }

    private static final class FakeAuthorizationRepository implements FePartnerAuthorizationRepository {
        private final Map<Long, FePartnerAuthorization> rows = new LinkedHashMap<>();
        private long idSeq = 1940L;

        @Override
        public FePartnerAuthorization selectById(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public PageResult<FePartnerAuthorization> selectPage(int pageNum, int pageSize, FePartnerAuthorizationQuery query,
                                                             List<Long> scopePartnerIds) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Long insert(FePartnerAuthorization entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), entity);
            return entity.getId();
        }

        @Override
        public int update(FePartnerAuthorization entity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<FePartnerAuthorization> selectByPartnerId(Long partnerId) {
            List<FePartnerAuthorization> result = new ArrayList<>();
            for (FePartnerAuthorization o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && Objects.equals(o.getPartnerId(), partnerId)) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public List<FePartnerAuthorization> selectByPartnerIds(List<Long> partnerIds) {
            throw new UnsupportedOperationException();
        }

        @Override
        public long countAll() {
            throw new UnsupportedOperationException();
        }
    }

    private static final class FakePartnerRepository implements FePartnerRepository {
        private final Map<Long, FePartner> rows = new LinkedHashMap<>();

        void seed(Long id, String shortName) {
            FePartner p = new FePartner();
            p.setId(id);
            p.setShortName(shortName);
            p.setDelFlag("0");
            rows.put(id, p);
        }

        @Override
        public FePartner selectById(Long id) {
            FePartner o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : o;
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException();
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException();
        }
    }
}
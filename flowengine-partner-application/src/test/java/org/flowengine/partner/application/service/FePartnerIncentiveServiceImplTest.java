package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerAccrualRunCmd;
import org.flowengine.partner.application.cmd.PartnerAccrualSettleCmd;
import org.flowengine.partner.application.cmd.PartnerAccrualSimulateCmd;
import org.flowengine.partner.application.dto.PartnerAccrualPreviewVO;
import org.flowengine.partner.application.dto.PartnerIncentiveCostVO;
import org.flowengine.partner.application.service.impl.FePartnerIncentiveServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentiveAccrual;
import org.flowengine.partner.domain.entity.FePartnerIncentivePolicy;
import org.flowengine.partner.domain.entity.FePartnerIncentiveTxn;
import org.flowengine.partner.domain.entity.FePartnerPriceProtection;
import org.flowengine.partner.domain.entity.FePartnerTier;
import org.flowengine.partner.domain.query.FePartnerIncentiveAccrualQuery;
import org.flowengine.partner.domain.query.FePartnerIncentivePolicyQuery;
import org.flowengine.partner.domain.query.FePartnerIncentiveTxnQuery;
import org.flowengine.partner.domain.query.FePartnerPriceProtectionQuery;
import org.flowengine.partner.domain.query.FePartnerTierQuery;
import org.flowengine.partner.domain.repository.FePartnerIncentiveAccrualRepository;
import org.flowengine.partner.domain.repository.FePartnerIncentivePolicyRepository;
import org.flowengine.partner.domain.repository.FePartnerIncentiveTxnRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceProtectionRepository;
import org.flowengine.partner.domain.repository.FePartnerTierRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 统一激励专项动作服务契约口径测试（契约 04 卷 §4.2，demo incentive.ts 同源）。
 * 钉住试算绝不落库、run 政策 active 守卫与覆盖警告子句、payoutType（mdf→cash 其余→deduct）、
 * confirm 无守卫、settle 双守卫 + 幂等、cost 五键恒在与价格保护归集（单一口径）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerIncentiveServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String POLICY_NOT_FOUND = "激励政策不存在或已删除";
    private static final String ACCRUAL_NOT_FOUND = "激励计提不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该激励计提";

    private final FakePolicyRepository policyRepo = new FakePolicyRepository();
    private final FakeTxnRepository txnRepo = new FakeTxnRepository();
    private final FakeAccrualRepository accrualRepo = new FakeAccrualRepository();
    private final FakeProtectionRepository protectionRepo = new FakeProtectionRepository();
    private final FakeTierRepository tierRepo = new FakeTierRepository();
    private final FePartnerIncentiveServiceImpl service = new FePartnerIncentiveServiceImpl(
            policyRepo, txnRepo, accrualRepo, protectionRepo, tierRepo);

    @Test
    void 试算_绝不落库_total为scale4() {
        Long policyId = seedPolicy("rebate", "amount", "active", "0", "0.03");
        seedTxn(101L, "60");
        seedTxn(101L, "60");
        seedTxn(102L, "100");
        PartnerAccrualSimulateCmd cmd = new PartnerAccrualSimulateCmd();
        cmd.setPolicyId(policyId);
        PartnerAccrualPreviewVO vo = service.simulate(cmd);
        assertEquals(2, vo.getLines().size());
        assertEquals(0, new BigDecimal("6.6000").compareTo(vo.getTotal()), "(120+100)×0.03");
        assertEquals(0, new BigDecimal("3.6000").compareTo(vo.getLines().get(0).getAmount()));
        assertEquals(0, new BigDecimal("120").compareTo(vo.getLines().get(0).getBasis()));
        assertNotNull(vo.getLines().get(0).getDetail());
        assertTrue(accrualRepo.rows.isEmpty(), "试算绝不写库");

        cmd.setPartnerIds(List.of(102L));
        PartnerAccrualPreviewVO filtered = service.simulate(cmd);
        assertEquals(1, filtered.getLines().size(), "partnerIds 后置过滤");
        assertEquals(102L, filtered.getLines().get(0).getPartnerId());
        assertEquals(0, new BigDecimal("3.0000").compareTo(filtered.getTotal()));
    }

    @Test
    void 试算与执行_守卫序() {
        assertEquals("请选择激励政策",
                assertThrows(ServiceException.class, () -> service.simulate(null)).getMessage());
        PartnerAccrualSimulateCmd noPolicy = new PartnerAccrualSimulateCmd();
        assertEquals("请选择激励政策",
                assertThrows(ServiceException.class, () -> service.simulate(noPolicy)).getMessage());
        noPolicy.setPolicyId(999999L);
        assertEquals(POLICY_NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.simulate(noPolicy)).getMessage());
        assertEquals("请选择激励政策",
                assertThrows(ServiceException.class, () -> service.run(null)).getMessage());
        PartnerAccrualRunCmd runCmd = new PartnerAccrualRunCmd();
        runCmd.setPolicyId(999999L);
        assertEquals(POLICY_NOT_FOUND,
                assertThrows(ServiceException.class, () -> service.run(runCmd)).getMessage());
    }

    @Test
    void 执行计提_政策必须active() {
        Long policyId = seedPolicy("rebate", "amount", "draft", "0", "0.03");
        seedTxn(101L, "100");
        PartnerAccrualRunCmd cmd = new PartnerAccrualRunCmd();
        cmd.setPolicyId(policyId);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("政策不在生效期内，无法计提",
                    assertThrows(ServiceException.class, () -> service.run(cmd)).getMessage());
        }
        assertTrue(accrualRepo.rows.isEmpty());
    }

    @Test
    void 执行计提_首次无警告_payoutType按政策类型() {
        Long rebateId = seedPolicy("rebate", "amount", "active", "0", "0.03");
        Long mdfId = seedPolicy("mdf", "amount", "active", "0", "0.02");
        seedTxn(101L, "100");
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerAccrualRunCmd cmd = new PartnerAccrualRunCmd();
            cmd.setPolicyId(rebateId);
            assertEquals("「返利政策」计提完成，共 1 条", service.run(cmd));
            FePartnerIncentiveAccrual a = accrualRepo.alive().get(0);
            assertEquals("accrued", a.getPayoutStatus());
            assertEquals("deduct", a.getPayoutType(), "非 mdf → deduct");
            assertEquals("2026-11", a.getPeriod());
            assertEquals(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")), a.getCalcTime());
            assertEquals(ME, a.getOwnerId());
            assertEquals("测试员", a.getOwnerName());
            assertEquals(1, a.getVersion());
            assertEquals("0", a.getDelFlag());

            cmd.setPolicyId(mdfId);
            service.run(cmd);
            List<FePartnerIncentiveAccrual> mdfAccruals = accrualRepo.selectByPolicyId(mdfId);
            assertEquals("cash", mdfAccruals.get(0).getPayoutType(), "mdf → cash");
        }
    }

    @Test
    void 执行计提_覆盖旧记录_警告子句() {
        Long policyId = seedPolicy("rebate", "amount", "active", "0", "0.03");
        seedTxn(101L, "100");
        seedTxn(102L, "100");
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerAccrualRunCmd cmd = new PartnerAccrualRunCmd();
            cmd.setPolicyId(policyId);
            service.run(cmd);
            assertEquals(2, accrualRepo.selectByPolicyId(policyId).size());
            String msg = service.run(cmd);
            assertEquals("「返利政策」本期已计提 2 条，重新计提将覆盖；「返利政策」计提完成，共 2 条", msg);
            assertEquals(2, accrualRepo.selectByPolicyId(policyId).size(), "旧记录软删后只剩新 2 条");
            assertEquals(4, accrualRepo.rows.size(), "软删保留历史 2 + 新 2");
        }
    }

    @Test
    void 确认_无前置守卫_乐观锁() {
        Long policyId = seedPolicy("rebate", "amount", "active", "0", "0.03");
        seedTxn(101L, "100");
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerAccrualRunCmd cmd = new PartnerAccrualRunCmd();
            cmd.setPolicyId(policyId);
            service.run(cmd);
            Long accrualId = accrualRepo.alive().get(0).getId();
            service.confirm(accrualId);
            assertEquals("confirmed", accrualRepo.selectById(accrualId).getPayoutStatus());
            assertEquals(2, accrualRepo.selectById(accrualId).getVersion());
            accrualRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.confirm(accrualId)).getMessage());
        }
    }

    @Test
    void 兑现_双守卫与幂等() {
        Long policyId = seedPolicy("rebate", "amount", "active", "0", "0.03");
        seedTxn(101L, "100");
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerAccrualRunCmd cmd = new PartnerAccrualRunCmd();
            cmd.setPolicyId(policyId);
            service.run(cmd);
            Long accrualId = accrualRepo.alive().get(0).getId();

            assertEquals("兑现信息不能为空",
                    assertThrows(ServiceException.class, () -> service.settle(accrualId, null)).getMessage());
            PartnerAccrualSettleCmd blank = new PartnerAccrualSettleCmd();
            assertEquals("兑付方式为必填项",
                    assertThrows(ServiceException.class, () -> service.settle(accrualId, blank)).getMessage());
            blank.setPayoutType("voucher");
            assertEquals("兑付方式不正确，应为 deduct/cash",
                    assertThrows(ServiceException.class, () -> service.settle(accrualId, blank)).getMessage());
            blank.setPayoutType("deduct");
            assertEquals("计提尚未确认，不能兑现",
                    assertThrows(ServiceException.class, () -> service.settle(accrualId, blank)).getMessage());

            service.confirm(accrualId);
            service.settle(accrualId, blank);
            assertEquals("deducted", accrualRepo.selectById(accrualId).getPayoutStatus());
            assertEquals("该计提已兑现",
                    assertThrows(ServiceException.class, () -> service.settle(accrualId, blank)).getMessage(),
                    "幂等：不得重复生成抵扣单");

            // cash 路径
            PartnerAccrualRunCmd run2 = new PartnerAccrualRunCmd();
            run2.setPolicyId(policyId);
            service.run(run2);
            Long cashId = accrualRepo.selectByPolicyId(policyId).get(0).getId();
            service.confirm(cashId);
            PartnerAccrualSettleCmd cash = new PartnerAccrualSettleCmd();
            cash.setPayoutType(" cash ");
            service.settle(cashId, cash);
            assertEquals("paid", accrualRepo.selectById(cashId).getPayoutStatus());
            assertEquals("cash", accrualRepo.selectById(cashId).getPayoutType(), "trim 后落库");
        }
    }

    @Test
    void 确认兑现_存在性与越权守卫() {
        Long foreignId;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            Long policyId = seedPolicy("rebate", "amount", "active", "0", "0.03");
            seedTxn(101L, "100");
            PartnerAccrualRunCmd cmd = new PartnerAccrualRunCmd();
            cmd.setPolicyId(policyId);
            service.run(cmd);
            foreignId = accrualRepo.alive().get(0).getId();
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("激励计提 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.confirm(null)).getMessage());
            assertEquals(ACCRUAL_NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.confirm(999999L)).getMessage());
            assertEquals(SCOPE_DENIED,
                    assertThrows(ServiceException.class, () -> service.confirm(foreignId)).getMessage());
            PartnerAccrualSettleCmd cmd = new PartnerAccrualSettleCmd();
            cmd.setPayoutType("deduct");
            assertEquals(SCOPE_DENIED,
                    assertThrows(ServiceException.class, () -> service.settle(foreignId, cmd)).getMessage());
        }
    }

    @Test
    void 成本_五键恒在_保护归集_政策缺失仍计total() {
        Long rebateId = seedPolicy("rebate", "amount", "active", "0", "0.03");
        Long spifId = seedPolicy("spif", "amount", "active", "0", "0.02");
        seedAccrual(rebateId, 101L, "3");
        seedAccrual(spifId, 101L, "2");
        seedAccrual(999999L, 101L, "1.5");
        seedProtection(101L, "approved", "4");
        seedProtection(101L, "settled", "1");
        seedProtection(101L, "draft", "99");
        seedProtection(102L, "approved", "50");

        PartnerIncentiveCostVO all = service.cost(null);
        assertEquals(0, new BigDecimal("61.5000").compareTo(all.getTotal()),
                "3+2+1.5+4+1+50（draft 99 不计）");
        assertEquals(5, all.getByType().size(), "五键恒在");
        assertEquals(0, new BigDecimal("3.0000").compareTo(all.getByType().get("rebate")));
        assertEquals(0, new BigDecimal("2.0000").compareTo(all.getByType().get("spif")));
        assertEquals(0, BigDecimal.ZERO.compareTo(all.getByType().get("mdf")));
        assertEquals(0, BigDecimal.ZERO.compareTo(all.getByType().get("ship_debit")));
        assertEquals(0, new BigDecimal("55.0000").compareTo(all.getByType().get("price_protection")));

        PartnerIncentiveCostVO one = service.cost(101L);
        assertEquals(0, new BigDecimal("11.5000").compareTo(one.getTotal()), "只计 101：3+2+1.5+4+1");
        assertEquals(0, new BigDecimal("5.0000").compareTo(one.getByType().get("price_protection")));
    }

    // ==================== 测试辅助 ====================

    private Long seedPolicy(String type, String calcType, String status, String threshold, String rate) {
        FePartnerIncentivePolicy p = new FePartnerIncentivePolicy();
        p.setName("返利政策");
        p.setType(type);
        p.setCalcType(calcType);
        p.setBaseType("sell_out");
        p.setPeriod("2026-11");
        p.setStatus(status);
        p.setThreshold(new BigDecimal(threshold));
        p.setRate(new BigDecimal(rate));
        p.setVersion(1);
        p.setDelFlag("0");
        return policyRepo.insert(p);
    }

    private void seedTxn(Long partnerId, String amount) {
        FePartnerIncentiveTxn t = new FePartnerIncentiveTxn();
        t.setPartnerId(partnerId);
        t.setTxnType("sell_out");
        t.setPeriod("2026-11");
        t.setAmount(new BigDecimal(amount));
        t.setQty(1);
        t.setSourceDoc("SO-" + partnerId);
        t.setVersion(1);
        t.setDelFlag("0");
        txnRepo.insert(t);
    }

    private void seedAccrual(Long policyId, Long partnerId, String amount) {
        FePartnerIncentiveAccrual a = new FePartnerIncentiveAccrual();
        a.setPolicyId(policyId);
        a.setPartnerId(partnerId);
        a.setPeriod("2026-11");
        a.setAccrualAmount(new BigDecimal(amount));
        a.setPayoutStatus("accrued");
        a.setVersion(1);
        a.setDelFlag("0");
        accrualRepo.insert(a);
    }

    private void seedProtection(Long partnerId, String status, String diff) {
        FePartnerPriceProtection p = new FePartnerPriceProtection();
        p.setPartnerId(partnerId);
        p.setStatus(status);
        p.setDiffAmount(new BigDecimal(diff));
        p.setVersion(1);
        p.setDelFlag("0");
        protectionRepo.insert(p);
    }

    private static MockedStatic<LoginHelper> loginAs(Long userId, Long deptId) {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(userId);
        login.when(LoginHelper::getDeptId).thenReturn(deptId);
        login.when(LoginHelper::getUsername).thenReturn("tester");
        login.when(LoginHelper::getNickName).thenReturn("测试员");
        login.when(LoginHelper::getDeptName).thenReturn("测试部");
        return login;
    }

    // ==================== fake 仓储 ====================

    private static final class FakePolicyRepository implements FePartnerIncentivePolicyRepository {
        private final Map<Long, FePartnerIncentivePolicy> rows = new LinkedHashMap<>();
        private long idSeq = 1800L;

        @Override
        public PageResult<FePartnerIncentivePolicy> selectPage(int pageNum, int pageSize, FePartnerIncentivePolicyQuery query) {
            throw new UnsupportedOperationException();
        }

        @Override
        public FePartnerIncentivePolicy selectById(Long id) {
            FePartnerIncentivePolicy o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : o;
        }

        @Override
        public List<FePartnerIncentivePolicy> selectByIds(Collection<Long> ids) {
            List<FePartnerIncentivePolicy> result = new ArrayList<>();
            for (FePartnerIncentivePolicy o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && ids.contains(o.getId())) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public Long insert(FePartnerIncentivePolicy entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), entity);
            return entity.getId();
        }

        @Override
        public int update(FePartnerIncentivePolicy entity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class FakeTxnRepository implements FePartnerIncentiveTxnRepository {
        private final Map<Long, FePartnerIncentiveTxn> rows = new LinkedHashMap<>();
        private long idSeq = 1820L;

        @Override
        public PageResult<FePartnerIncentiveTxn> selectPage(int pageNum, int pageSize, FePartnerIncentiveTxnQuery query) {
            throw new UnsupportedOperationException();
        }

        @Override
        public FePartnerIncentiveTxn selectById(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<FePartnerIncentiveTxn> selectByPeriodAndType(String period, String txnType) {
            List<FePartnerIncentiveTxn> result = new ArrayList<>();
            for (FePartnerIncentiveTxn o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && Objects.equals(o.getPeriod(), period)
                        && Objects.equals(o.getTxnType(), txnType)) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public Long insert(FePartnerIncentiveTxn entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), entity);
            return entity.getId();
        }

        @Override
        public int update(FePartnerIncentiveTxn entity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class FakeAccrualRepository implements FePartnerIncentiveAccrualRepository {
        private final Map<Long, FePartnerIncentiveAccrual> rows = new LinkedHashMap<>();
        private long idSeq = 1840L;
        boolean failNextUpdate;

        List<FePartnerIncentiveAccrual> alive() {
            List<FePartnerIncentiveAccrual> result = new ArrayList<>();
            for (FePartnerIncentiveAccrual o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerIncentiveAccrual> selectPage(int pageNum, int pageSize, FePartnerIncentiveAccrualQuery query) {
            throw new UnsupportedOperationException();
        }

        @Override
        public FePartnerIncentiveAccrual selectById(Long id) {
            FePartnerIncentiveAccrual o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerIncentiveAccrual> selectByPolicyId(Long policyId) {
            List<FePartnerIncentiveAccrual> result = new ArrayList<>();
            for (FePartnerIncentiveAccrual o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && Objects.equals(o.getPolicyId(), policyId)) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public List<FePartnerIncentiveAccrual> selectByPartnerId(Long partnerId) {
            List<FePartnerIncentiveAccrual> result = new ArrayList<>();
            for (FePartnerIncentiveAccrual o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && Objects.equals(o.getPartnerId(), partnerId)) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public List<FePartnerIncentiveAccrual> selectAll() {
            List<FePartnerIncentiveAccrual> result = new ArrayList<>();
            for (FePartnerIncentiveAccrual o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public int deleteByPolicyId(Long policyId) {
            int c = 0;
            for (FePartnerIncentiveAccrual o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && Objects.equals(o.getPolicyId(), policyId)) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        @Override
        public Long insert(FePartnerIncentiveAccrual entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerIncentiveAccrual entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerIncentiveAccrual stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerIncentiveAccrual next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException();
        }

        private static FePartnerIncentiveAccrual copy(FePartnerIncentiveAccrual s) {
            FePartnerIncentiveAccrual d = new FePartnerIncentiveAccrual();
            d.setId(s.getId());
            d.setPolicyId(s.getPolicyId());
            d.setPartnerId(s.getPartnerId());
            d.setPeriod(s.getPeriod());
            d.setBaseAmount(s.getBaseAmount());
            d.setAccrualAmount(s.getAccrualAmount());
            d.setPayoutStatus(s.getPayoutStatus());
            d.setPayoutType(s.getPayoutType());
            d.setCalcTime(s.getCalcTime());
            d.setHitNote(s.getHitNote());
            d.setOwnerId(s.getOwnerId());
            d.setOwnerName(s.getOwnerName());
            d.setDeptId(s.getDeptId());
            d.setDeptName(s.getDeptName());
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

    private static final class FakeProtectionRepository implements FePartnerPriceProtectionRepository {
        private final Map<Long, FePartnerPriceProtection> rows = new LinkedHashMap<>();
        private long idSeq = 1860L;

        @Override
        public PageResult<FePartnerPriceProtection> selectPage(int pageNum, int pageSize, FePartnerPriceProtectionQuery query) {
            throw new UnsupportedOperationException();
        }

        @Override
        public FePartnerPriceProtection selectById(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<FePartnerPriceProtection> selectAll() {
            List<FePartnerPriceProtection> result = new ArrayList<>();
            for (FePartnerPriceProtection o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public Long insert(FePartnerPriceProtection entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), entity);
            return entity.getId();
        }

        @Override
        public int update(FePartnerPriceProtection entity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class FakeTierRepository implements FePartnerTierRepository {
        @Override
        public FePartnerTier selectById(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public PageResult<FePartnerTier> selectPage(int pageNum, int pageSize, FePartnerTierQuery query,
                                                    List<Long> scopePartnerIds) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Long insert(FePartnerTier entity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int update(FePartnerTier entity) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<FePartnerTier> selectByPartnerId(Long partnerId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<FePartnerTier> selectByPartnerIds(List<Long> partnerIds) {
            return List.of();
        }
    }
}
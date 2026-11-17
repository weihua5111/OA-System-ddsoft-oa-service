package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerIncentivePolicyCmd;
import org.flowengine.partner.application.service.impl.FePartnerIncentivePolicyServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentivePolicy;
import org.flowengine.partner.domain.query.FePartnerIncentivePolicyQuery;
import org.flowengine.partner.domain.repository.FePartnerIncentivePolicyRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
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
import static org.mockito.Mockito.mockStatic;

/**
 * 激励政策应用服务契约口径测试（契约 04 卷 §4.2 incentivePolicy，company 档）。
 * 钉住必填守卫序（type/name/calcType/period）、四组枚举文案、
 * 缺省值（baseType=sell_out、status=draft、partnerScope=all、金额 0、bonusTierScope/desc 空串）、
 * 部分更新 + version、存在性守卫；company 档不做归属收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerIncentivePolicyServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "激励政策不存在或已删除";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerIncentivePolicyServiceImpl service = new FePartnerIncentivePolicyServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("激励政策信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("政策类型为必填项",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerIncentivePolicyCmd())).getMessage());
            PartnerIncentivePolicyCmd cmd = cmd("rebate", "季度返利", "amount", "2026-Q4");
            cmd.setName(null);
            assertEquals("政策名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setName("季度返利");
            cmd.setCalcType(null);
            assertEquals("计算方式为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setCalcType("amount");
            cmd.setPeriod(null);
            assertEquals("计提期间为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPeriod("2026-Q4");

            cmd.setType("unknown");
            assertEquals("激励政策类型不正确，应为 rebate/mdf/spif/ship_debit/price_protection",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setType("rebate");
            cmd.setCalcType("unknown");
            assertEquals("计算方式不正确，应为 amount/qty/tier/achievement",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setCalcType("amount");
            cmd.setBaseType("unknown");
            assertEquals("计提基准不正确，应为 sell_in/sell_out",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setBaseType(null);
            cmd.setStatus("unknown");
            assertEquals("激励政策状态不正确，应为 draft/active/paused/expired",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            cmd.setStatus(null);
            Long id = service.create(cmd);
            FePartnerIncentivePolicy e = repo.selectById(id);
            assertEquals("sell_out", e.getBaseType(), "baseType 缺省 sell_out");
            assertEquals("draft", e.getStatus(), "status 缺省 draft");
            assertEquals("all", e.getPartnerScope(), "partnerScope 缺省 all");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getThreshold()));
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getRate()));
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getTierBonusRate()));
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getBudget()));
            assertEquals("", e.getBonusTierScope());
            assertEquals("", e.getDesc());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
        }
    }

    @Test
    void 修改_部分更新与乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.create(cmd("rebate", "季度返利", "amount", "2026-Q4"));
            assertEquals("激励政策 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> {
                        PartnerIncentivePolicyCmd missing = new PartnerIncentivePolicyCmd();
                        missing.setId(999999L);
                        missing.setVersion(1);
                        service.update(missing);
                    }).getMessage());

            PartnerIncentivePolicyCmd partial = new PartnerIncentivePolicyCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setRate(new BigDecimal("0.03"));
            partial.setStatus("active");
            service.update(partial);
            FePartnerIncentivePolicy after = repo.selectById(id);
            assertEquals(0, new BigDecimal("0.03").compareTo(after.getRate()));
            assertEquals("active", after.getStatus());
            assertEquals("季度返利", after.getName(), "未传字段保持原值");
            assertEquals("amount", after.getCalcType());
            assertEquals(2, after.getVersion());

            PartnerIncentivePolicyCmd wrongVersion = new PartnerIncentivePolicyCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());

            PartnerIncentivePolicyCmd badType = new PartnerIncentivePolicyCmd();
            badType.setId(id);
            badType.setVersion(2);
            badType.setType("unknown");
            assertEquals("激励政策类型不正确，应为 rebate/mdf/spif/ship_debit/price_protection",
                    assertThrows(ServiceException.class, () -> service.update(badType)).getMessage());

            PartnerIncentivePolicyCmd conflict = new PartnerIncentivePolicyCmd();
            conflict.setId(id);
            conflict.setVersion(2);
            repo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(conflict)).getMessage());
        }
    }

    @Test
    void 详情删除_存在性守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("激励政策 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的激励政策",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的激励政策",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long id = service.create(cmd("rebate", "季度返利", "amount", "2026-Q4"));
            assertNotNull(service.detail(id));
            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
    }

    @Test
    void 分页_页码归一与company档不收敛() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            service.create(cmd("rebate", "政策一", "amount", "2026-Q4"));
            service.create(cmd("mdf", "政策二", "qty", "2026-Q4"));

            PageResult<FePartnerIncentivePolicy> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
            assertEquals(2, capped.getTotal(), "company 档非超管也可见全量");
            assertEquals(10, service.page(1, -5, null).getPageSize());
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

    private static PartnerIncentivePolicyCmd cmd(String type, String name, String calcType, String period) {
        PartnerIncentivePolicyCmd cmd = new PartnerIncentivePolicyCmd();
        cmd.setType(type);
        cmd.setName(name);
        cmd.setCalcType(calcType);
        cmd.setPeriod(period);
        return cmd;
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    private static final class FakeRepository implements FePartnerIncentivePolicyRepository {
        private final Map<Long, FePartnerIncentivePolicy> rows = new LinkedHashMap<>();
        private long idSeq = 2020L;
        boolean failNextUpdate;

        private List<FePartnerIncentivePolicy> alive() {
            List<FePartnerIncentivePolicy> result = new ArrayList<>();
            for (FePartnerIncentivePolicy o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerIncentivePolicy> selectPage(int pageNum, int pageSize, FePartnerIncentivePolicyQuery query) {
            return slice(alive(), pageNum, pageSize);
        }

        @Override
        public FePartnerIncentivePolicy selectById(Long id) {
            FePartnerIncentivePolicy o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerIncentivePolicy> selectByIds(Collection<Long> ids) {
            List<FePartnerIncentivePolicy> result = new ArrayList<>();
            for (Long id : ids) {
                FePartnerIncentivePolicy o = selectById(id);
                if (o != null) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public Long insert(FePartnerIncentivePolicy entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerIncentivePolicy entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerIncentivePolicy stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerIncentivePolicy next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerIncentivePolicy o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerIncentivePolicy copy(FePartnerIncentivePolicy s) {
            FePartnerIncentivePolicy d = new FePartnerIncentivePolicy();
            d.setId(s.getId());
            d.setType(s.getType());
            d.setName(s.getName());
            d.setPartnerScope(s.getPartnerScope());
            d.setBaseType(s.getBaseType());
            d.setCalcType(s.getCalcType());
            d.setThreshold(s.getThreshold());
            d.setRate(s.getRate());
            d.setTierBonusRate(s.getTierBonusRate());
            d.setBonusTierScope(s.getBonusTierScope());
            d.setPeriod(s.getPeriod());
            d.setStatus(s.getStatus());
            d.setBudget(s.getBudget());
            d.setDesc(s.getDesc());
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
}
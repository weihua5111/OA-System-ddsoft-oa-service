package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerIncentiveAccrualCmd;
import org.flowengine.partner.application.service.impl.FePartnerIncentiveAccrualServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentiveAccrual;
import org.flowengine.partner.domain.query.FePartnerIncentiveAccrualQuery;
import org.flowengine.partner.domain.repository.FePartnerIncentiveAccrualRepository;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 激励计提应用服务契约口径测试（契约 04 卷 §4.2 incentiveAccrual，owner 档）。
 * 钉住政策/伙伴/必填守卫序、calcTime 日期校验、payoutStatus 缺省 accrued、payoutType 缺省 deduct、
 * 金额缺省 0、hitNote 缺省空串、部分更新 + version、越权 403、列表收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerIncentiveAccrualServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "激励计提不存在或已删除";
    private static final String FORBIDDEN = "没有权限操作该激励计提";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerIncentiveAccrualServiceImpl service = new FePartnerIncentiveAccrualServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("激励计提信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("请选择激励政策",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerIncentiveAccrualCmd())).getMessage());
            PartnerIncentiveAccrualCmd cmd = cmd(901L, 101L, "2026-11", "2026-11-30");
            cmd.setPartnerId(null);
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPartnerId(101L);
            cmd.setPeriod(null);
            assertEquals("计提期间为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPeriod("2026-11");
            cmd.setCalcTime(null);
            assertEquals("计提日期为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setCalcTime("2026-11-30");
            cmd.setCalcTime("2026.11.30");
            assertTrue(assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage()
                    .endsWith("格式不正确，应为 yyyy-MM-dd"));
            cmd.setCalcTime("2026-11-30");
            cmd.setPayoutStatus("unknown");
            assertEquals("兑付状态不正确，应为 accrued/confirmed/paid/deducted",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPayoutStatus(null);
            cmd.setPayoutType("unknown");
            assertEquals("兑付方式不正确，应为 deduct/cash",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            cmd.setPayoutType(null);
            Long id = service.create(cmd);
            FePartnerIncentiveAccrual e = repo.selectById(id);
            assertEquals("accrued", e.getPayoutStatus(), "payoutStatus 缺省 accrued");
            assertEquals("deduct", e.getPayoutType(), "payoutType 缺省 deduct");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getBaseAmount()));
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getAccrualAmount()));
            assertEquals("", e.getHitNote());
            assertEquals(ME, e.getOwnerId());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
        }
    }

    @Test
    void 修改_部分更新与乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.create(cmd(901L, 101L, "2026-11", "2026-11-30"));
            assertEquals("激励计提 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());

            PartnerIncentiveAccrualCmd partial = new PartnerIncentiveAccrualCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setAccrualAmount(new BigDecimal("3.3"));
            partial.setPayoutStatus("confirmed");
            service.update(partial);
            FePartnerIncentiveAccrual after = repo.selectById(id);
            assertEquals(0, new BigDecimal("3.3").compareTo(after.getAccrualAmount()));
            assertEquals("confirmed", after.getPayoutStatus());
            assertEquals("2026-11", after.getPeriod(), "未传字段保持原值");
            assertEquals(2, after.getVersion());

            PartnerIncentiveAccrualCmd wrongVersion = new PartnerIncentiveAccrualCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());

            PartnerIncentiveAccrualCmd badStatus = new PartnerIncentiveAccrualCmd();
            badStatus.setId(id);
            badStatus.setVersion(2);
            badStatus.setPayoutStatus("unknown");
            assertEquals("兑付状态不正确，应为 accrued/confirmed/paid/deducted",
                    assertThrows(ServiceException.class, () -> service.update(badStatus)).getMessage());

            PartnerIncentiveAccrualCmd conflict = new PartnerIncentiveAccrualCmd();
            conflict.setId(id);
            conflict.setVersion(2);
            repo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(conflict)).getMessage());
        }
    }

    @Test
    void 详情删除_存在性与越权守卫() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("激励计提 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的激励计提",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的激励计提",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long otherId = seedOther();
            ServiceException detailEx = assertThrows(ServiceException.class, () -> service.detail(otherId));
            assertEquals(FORBIDDEN, detailEx.getMessage());
            assertEquals(Integer.valueOf(403), detailEx.getCode());
            ServiceException removeEx = assertThrows(ServiceException.class, () -> service.remove(List.of(otherId)));
            assertEquals(FORBIDDEN, removeEx.getMessage());
            assertNotNull(repo.selectById(otherId), "越权删除不得落库");

            Long id = service.create(cmd(901L, 101L, "2026-11", "2026-11-30"));
            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
    }

    @Test
    void 分页_三档收敛与降级() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            service.create(cmd(901L, 101L, "2026-11", "2026-11-30"));
            seedOther();

            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerIncentiveAccrualQuery allQuery = new FePartnerIncentiveAccrualQuery();
            allQuery.setScope("all");
            assertEquals(1, service.page(1, 10, allQuery).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerIncentiveAccrual> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerIncentiveAccrualQuery allQuery = new FePartnerIncentiveAccrualQuery();
            allQuery.setScope("all");
            assertEquals(2, service.page(1, 10, allQuery).getTotal(), "超管 all 不收敛");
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

    private static MockedStatic<LoginHelper> loginAsAdmin() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(true);
        login.when(LoginHelper::getUserId).thenReturn(1L);
        login.when(LoginHelper::getDeptId).thenReturn(100L);
        login.when(LoginHelper::getUsername).thenReturn("admin");
        login.when(LoginHelper::getNickName).thenReturn("超管");
        login.when(LoginHelper::getDeptName).thenReturn("管理部");
        return login;
    }

    private static PartnerIncentiveAccrualCmd cmd(Long policyId, Long partnerId, String period, String calcTime) {
        PartnerIncentiveAccrualCmd cmd = new PartnerIncentiveAccrualCmd();
        cmd.setPolicyId(policyId);
        cmd.setPartnerId(partnerId);
        cmd.setPeriod(period);
        cmd.setCalcTime(calcTime);
        return cmd;
    }

    private Long seedOther() {
        FePartnerIncentiveAccrual e = new FePartnerIncentiveAccrual();
        e.setPolicyId(902L);
        e.setPartnerId(102L);
        e.setPeriod("2026-11");
        e.setCalcTime("2026-11-30");
        e.setBaseAmount(BigDecimal.ZERO);
        e.setAccrualAmount(BigDecimal.ZERO);
        e.setPayoutStatus("accrued");
        e.setPayoutType("deduct");
        e.setHitNote("");
        e.setOwnerId(OTHER);
        e.setOwnerName("其他人");
        e.setDeptId(OTHER_DEPT);
        e.setDeptName("其他部");
        e.setVersion(1);
        e.setDelFlag("0");
        return repo.insert(e);
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    private static final class FakeRepository implements FePartnerIncentiveAccrualRepository {
        private final Map<Long, FePartnerIncentiveAccrual> rows = new LinkedHashMap<>();
        private long idSeq = 2060L;
        boolean failNextUpdate;

        private List<FePartnerIncentiveAccrual> alive() {
            List<FePartnerIncentiveAccrual> result = new ArrayList<>();
            for (FePartnerIncentiveAccrual o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerIncentiveAccrual> selectPage(int pageNum, int pageSize, FePartnerIncentiveAccrualQuery query) {
            List<FePartnerIncentiveAccrual> visible = new ArrayList<>();
            for (FePartnerIncentiveAccrual o : alive()) {
                if (query.getOwnerId() != null && !Objects.equals(o.getOwnerId(), query.getOwnerId())) {
                    continue;
                }
                if (query.getDeptId() != null && !Objects.equals(o.getDeptId(), query.getDeptId())) {
                    continue;
                }
                visible.add(o);
            }
            return slice(visible, pageNum, pageSize);
        }

        @Override
        public FePartnerIncentiveAccrual selectById(Long id) {
            FePartnerIncentiveAccrual o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerIncentiveAccrual> selectByPolicyId(Long policyId) {
            List<FePartnerIncentiveAccrual> result = new ArrayList<>();
            for (FePartnerIncentiveAccrual o : alive()) {
                if (Objects.equals(o.getPolicyId(), policyId)) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public List<FePartnerIncentiveAccrual> selectByPartnerId(Long partnerId) {
            List<FePartnerIncentiveAccrual> result = new ArrayList<>();
            for (FePartnerIncentiveAccrual o : alive()) {
                if (Objects.equals(o.getPartnerId(), partnerId)) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public List<FePartnerIncentiveAccrual> selectAll() {
            return alive();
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
            int c = 0;
            for (Long id : ids) {
                FePartnerIncentiveAccrual o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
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
}
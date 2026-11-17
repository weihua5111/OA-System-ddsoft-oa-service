package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerIncentiveTxnCmd;
import org.flowengine.partner.application.service.impl.FePartnerIncentiveTxnServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentiveTxn;
import org.flowengine.partner.domain.query.FePartnerIncentiveTxnQuery;
import org.flowengine.partner.domain.repository.FePartnerIncentiveTxnRepository;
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
 * 激励交易流水应用服务契约口径测试（契约 04 卷 §4.2 incentiveTxn，owner 档）。
 * 钉住伙伴/必填守卫序、txnType 三值枚举、txnDate 日期格式校验、qty/amount 缺省 0、
 * 部分更新 + version、越权 403、列表 mine/dept/all 收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerIncentiveTxnServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "激励交易流水不存在或已删除";
    private static final String FORBIDDEN = "没有权限操作该激励交易流水";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerIncentiveTxnServiceImpl service = new FePartnerIncentiveTxnServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("激励交易流水信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerIncentiveTxnCmd())).getMessage());
            PartnerIncentiveTxnCmd cmd = cmd(101L, "sell_out", "2026-11", "SKU-A", "SO-001", "2026-11-10");
            cmd.setTxnType(null);
            assertEquals("交易类型为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setTxnType("sell_out");
            cmd.setPeriod(null);
            assertEquals("期间为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPeriod("2026-11");
            cmd.setProduct(null);
            assertEquals("产品为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setProduct("SKU-A");
            cmd.setSourceDoc(null);
            assertEquals("来源单据号为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setSourceDoc("SO-001");
            cmd.setTxnDate(null);
            assertEquals("交易日期为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setTxnDate("2026-11-10");
            cmd.setTxnType("unknown");
            assertEquals("交易类型不正确，应为 sell_in/sell_out/invoice",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setTxnType("sell_out");
            cmd.setTxnDate("2026/11/10");
            assertTrue(assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage()
                    .endsWith("格式不正确，应为 yyyy-MM-dd"), "日期格式校验");

            cmd.setTxnDate("2026-11-10");
            Long id = service.create(cmd);
            FePartnerIncentiveTxn e = repo.selectById(id);
            assertEquals(0, e.getQty(), "qty 缺省 0");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getAmount()), "amount 缺省 0");
            assertEquals(ME, e.getOwnerId());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
        }
    }

    @Test
    void 修改_部分更新与乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.create(cmd(101L, "sell_out", "2026-11", "SKU-A", "SO-001", "2026-11-10"));
            assertEquals("激励交易流水 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());

            PartnerIncentiveTxnCmd partial = new PartnerIncentiveTxnCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setQty(20);
            partial.setAmount(new BigDecimal("6.6"));
            service.update(partial);
            FePartnerIncentiveTxn after = repo.selectById(id);
            assertEquals(20, after.getQty());
            assertEquals(0, new BigDecimal("6.6").compareTo(after.getAmount()));
            assertEquals("SO-001", after.getSourceDoc(), "未传字段保持原值");
            assertEquals(2, after.getVersion());

            PartnerIncentiveTxnCmd wrongVersion = new PartnerIncentiveTxnCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());

            PartnerIncentiveTxnCmd badDate = new PartnerIncentiveTxnCmd();
            badDate.setId(id);
            badDate.setVersion(2);
            badDate.setTxnDate("20261110");
            assertTrue(assertThrows(ServiceException.class, () -> service.update(badDate)).getMessage()
                    .endsWith("格式不正确，应为 yyyy-MM-dd"));

            PartnerIncentiveTxnCmd conflict = new PartnerIncentiveTxnCmd();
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
            assertEquals("激励交易流水 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的激励交易流水",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的激励交易流水",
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

            Long id = service.create(cmd(101L, "sell_out", "2026-11", "SKU-A", "SO-001", "2026-11-10"));
            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
    }

    @Test
    void 分页_三档收敛与降级() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            service.create(cmd(101L, "sell_out", "2026-11", "SKU-A", "SO-001", "2026-11-10"));
            seedOther();

            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerIncentiveTxnQuery allQuery = new FePartnerIncentiveTxnQuery();
            allQuery.setScope("all");
            assertEquals(1, service.page(1, 10, allQuery).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerIncentiveTxn> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerIncentiveTxnQuery allQuery = new FePartnerIncentiveTxnQuery();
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

    private static PartnerIncentiveTxnCmd cmd(Long partnerId, String txnType, String period,
                                              String product, String sourceDoc, String txnDate) {
        PartnerIncentiveTxnCmd cmd = new PartnerIncentiveTxnCmd();
        cmd.setPartnerId(partnerId);
        cmd.setTxnType(txnType);
        cmd.setPeriod(period);
        cmd.setProduct(product);
        cmd.setSourceDoc(sourceDoc);
        cmd.setTxnDate(txnDate);
        return cmd;
    }

    private Long seedOther() {
        FePartnerIncentiveTxn e = new FePartnerIncentiveTxn();
        e.setPartnerId(102L);
        e.setTxnType("sell_in");
        e.setPeriod("2026-11");
        e.setProduct("SKU-B");
        e.setSourceDoc("PO-002");
        e.setTxnDate("2026-11-11");
        e.setQty(0);
        e.setAmount(BigDecimal.ZERO);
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

    private static final class FakeRepository implements FePartnerIncentiveTxnRepository {
        private final Map<Long, FePartnerIncentiveTxn> rows = new LinkedHashMap<>();
        private long idSeq = 2040L;
        boolean failNextUpdate;

        private List<FePartnerIncentiveTxn> alive() {
            List<FePartnerIncentiveTxn> result = new ArrayList<>();
            for (FePartnerIncentiveTxn o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerIncentiveTxn> selectPage(int pageNum, int pageSize, FePartnerIncentiveTxnQuery query) {
            List<FePartnerIncentiveTxn> visible = new ArrayList<>();
            for (FePartnerIncentiveTxn o : alive()) {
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
        public FePartnerIncentiveTxn selectById(Long id) {
            FePartnerIncentiveTxn o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerIncentiveTxn> selectByPeriodAndType(String period, String txnType) {
            List<FePartnerIncentiveTxn> result = new ArrayList<>();
            for (FePartnerIncentiveTxn o : alive()) {
                if (Objects.equals(o.getPeriod(), period) && Objects.equals(o.getTxnType(), txnType)) {
                    result.add(o);
                }
            }
            return result;
        }

        @Override
        public Long insert(FePartnerIncentiveTxn entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerIncentiveTxn entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerIncentiveTxn stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerIncentiveTxn next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerIncentiveTxn o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerIncentiveTxn copy(FePartnerIncentiveTxn s) {
            FePartnerIncentiveTxn d = new FePartnerIncentiveTxn();
            d.setId(s.getId());
            d.setPartnerId(s.getPartnerId());
            d.setTxnType(s.getTxnType());
            d.setPeriod(s.getPeriod());
            d.setProduct(s.getProduct());
            d.setQty(s.getQty());
            d.setAmount(s.getAmount());
            d.setTxnDate(s.getTxnDate());
            d.setSourceDoc(s.getSourceDoc());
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
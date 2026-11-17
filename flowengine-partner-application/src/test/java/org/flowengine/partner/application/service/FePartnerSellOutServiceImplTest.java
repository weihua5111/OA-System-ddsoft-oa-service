package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerSellOutSummaryCmd;
import org.flowengine.partner.application.service.impl.FePartnerSellOutServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSellOut;
import org.flowengine.partner.domain.query.FePartnerSellOutQuery;
import org.flowengine.partner.domain.repository.FePartnerSellOutRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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
 * 动销汇总应用服务契约口径测试（契约 03 卷通用资源 sellOut / 附录 A.39，owner 档）。
 * 钉住必填守卫序（经销商/期间/SKU）、sold/amount 缺省 0、部分更新 + version 乐观锁、
 * owner/dept/all 范围收敛。cmd 类名 PartnerSellOutSummaryCmd（避免与专项报单 cmd 仅大小写不同）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerSellOutServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "动销汇总不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该动销汇总";

    private final FakeSellOutRepository repo = new FakeSellOutRepository();
    private final FePartnerSellOutServiceImpl service = new FePartnerSellOutServiceImpl(repo);

    @Test
    void 创建_默认值与登录归属() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerSellOutSummaryCmd cmd = summaryCmd(" 经销商A ", " 2026-11 ", " SKU-1 ");
            Long id = service.create(cmd);
            FePartnerSellOut e = repo.selectById(id);
            assertNotNull(e);
            assertEquals("经销商A", e.getDealer());
            assertEquals("2026-11", e.getPeriod());
            assertEquals("SKU-1", e.getSku());
            assertEquals(BigDecimal.ZERO, e.getSold(), "sold 缺省 0");
            assertEquals(BigDecimal.ZERO, e.getAmount(), "amount 缺省 0");
            assertEquals(ME, e.getOwnerId());
            assertEquals("测试员", e.getOwnerName());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals("tester", e.getCreateBy());
        }
    }

    @Test
    void 创建_守卫序文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("动销汇总信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("经销商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(summaryCmd(" ", "2026-11", "SKU-1"))).getMessage());
            assertEquals("期间为必填项",
                    assertThrows(ServiceException.class, () -> service.create(summaryCmd("经销商A", " ", "SKU-1"))).getMessage());
            assertEquals("SKU 为必填项",
                    assertThrows(ServiceException.class, () -> service.create(summaryCmd("经销商A", "2026-11", " "))).getMessage());
        }
    }

    @Test
    void 修改_部分更新与version乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(summaryCmd("经销商A", "2026-11", "SKU-1"));
            PartnerSellOutSummaryCmd cmd = new PartnerSellOutSummaryCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setSold(bd("30"));
            service.update(cmd);
            FePartnerSellOut e = repo.selectById(id);
            assertEquals(bd("30"), e.getSold());
            assertEquals(BigDecimal.ZERO, e.getAmount(), "null 字段不改");
            assertEquals("SKU-1", e.getSku());
            assertEquals(2, e.getVersion());

            PartnerSellOutSummaryCmd blankSku = new PartnerSellOutSummaryCmd();
            blankSku.setId(id);
            blankSku.setVersion(2);
            blankSku.setSku(" ");
            assertEquals("SKU 为必填项",
                    assertThrows(ServiceException.class, () -> service.update(blankSku)).getMessage());

            PartnerSellOutSummaryCmd stale = new PartnerSellOutSummaryCmd();
            stale.setId(id);
            stale.setVersion(1);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            PartnerSellOutSummaryCmd noVersion = new PartnerSellOutSummaryCmd();
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());
            repo.failNextUpdate = true;
            PartnerSellOutSummaryCmd ok = new PartnerSellOutSummaryCmd();
            ok.setId(id);
            ok.setVersion(2);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(ok)).getMessage());
        }
    }

    @Test
    void 修改删除详情_守卫序与越权() {
        Long foreignId;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(summaryCmd("他人经销商", "2026-11", "SKU-F"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("动销汇总 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            assertEquals("动销汇总 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.detail(foreignId)).getMessage());

            PartnerSellOutSummaryCmd cmd = new PartnerSellOutSummaryCmd();
            cmd.setId(foreignId);
            cmd.setVersion(1);
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());

            assertEquals("请选择要删除的动销汇总",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的动销汇总",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long mine = service.create(summaryCmd("我的经销商", "2026-11", "SKU-M"));
            assertNotNull(service.detail(mine));
            service.remove(List.of(mine));
            assertNull(repo.selectById(mine));
        }
    }

    @Test
    void 分页_归属收敛与归一() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(summaryCmd("我的经销商", "2026-11", "SKU-M"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(summaryCmd("他人经销商", "2026-11", "SKU-F"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerSellOutQuery dept = new FePartnerSellOutQuery();
            dept.setScope("dept");
            assertEquals(1, service.page(1, 10, dept).getTotal());
            FePartnerSellOutQuery all = new FePartnerSellOutQuery();
            all.setScope("all");
            assertEquals(1, service.page(1, 10, all).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerSellOut> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerSellOutQuery all = new FePartnerSellOutQuery();
            all.setScope("all");
            assertEquals(2, service.page(1, 10, all).getTotal(), "超管 all 不收敛");
        }
    }

    // ==================== 测试辅助 ====================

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

    private static MockedStatic<LoginHelper> loginAsAdmin() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(true);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        login.when(LoginHelper::getDeptId).thenReturn(MY_DEPT);
        login.when(LoginHelper::getUsername).thenReturn("admin");
        login.when(LoginHelper::getNickName).thenReturn("超管");
        login.when(LoginHelper::getDeptName).thenReturn("管理部");
        return login;
    }

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private PartnerSellOutSummaryCmd summaryCmd(String dealer, String period, String sku) {
        PartnerSellOutSummaryCmd cmd = new PartnerSellOutSummaryCmd();
        cmd.setDealer(dealer);
        cmd.setPeriod(period);
        cmd.setSku(sku);
        return cmd;
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeSellOutRepository implements FePartnerSellOutRepository {
        private final Map<Long, FePartnerSellOut> rows = new LinkedHashMap<>();
        private long idSeq = 1500L;
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerSellOut> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                 String keyword, String period, String sort, String orderDirection) {
            List<FePartnerSellOut> alive = new ArrayList<>();
            for (FePartnerSellOut o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(o.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(o.getDeptId())) {
                    continue;
                }
                alive.add(copy(o));
            }
            return slice(alive, pageNum, pageSize);
        }

        @Override
        public FePartnerSellOut selectById(Long id) {
            FePartnerSellOut o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerSellOut entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerSellOut entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerSellOut stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerSellOut next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerSellOut o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerSellOut copy(FePartnerSellOut s) {
            FePartnerSellOut d = new FePartnerSellOut();
            d.setId(s.getId());
            d.setDealer(s.getDealer());
            d.setPeriod(s.getPeriod());
            d.setSku(s.getSku());
            d.setSold(s.getSold());
            d.setAmount(s.getAmount());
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
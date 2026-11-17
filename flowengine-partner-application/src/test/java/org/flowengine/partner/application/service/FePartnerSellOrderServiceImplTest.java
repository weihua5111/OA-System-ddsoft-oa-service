package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerSellOrderCmd;
import org.flowengine.partner.application.service.impl.FePartnerSellOrderServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSellOrder;
import org.flowengine.partner.domain.query.FePartnerSellOrderQuery;
import org.flowengine.partner.domain.repository.FePartnerSellOrderRepository;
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
 * 销售订单应用服务契约口径测试（契约 03 卷通用资源 sellOrder / 附录 A.37，owner 档）。
 * 钉住必填守卫序（订单号/经销商/日期）、status 缺省 pending 与枚举校验、
 * 金额缺省 0、部分更新 + version 乐观锁、owner/dept/all 范围收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerSellOrderServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "销售订单不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该销售订单";

    private final FakeSellOrderRepository repo = new FakeSellOrderRepository();
    private final FePartnerSellOrderServiceImpl service = new FePartnerSellOrderServiceImpl(repo);

    @Test
    void 创建_默认值与登录归属() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerSellOrderCmd cmd = orderCmd(" SO-001 ", " 经销商A ", " 2026-11-16 ");
            Long id = service.create(cmd);
            FePartnerSellOrder e = repo.selectById(id);
            assertNotNull(e);
            assertEquals("SO-001", e.getOrderNo());
            assertEquals("经销商A", e.getDealer());
            assertEquals("2026-11-16", e.getDate());
            assertEquals(BigDecimal.ZERO, e.getAmount(), "金额缺省 0");
            assertEquals("pending", e.getStatus(), "status 缺省 pending");
            assertEquals(ME, e.getOwnerId());
            assertEquals("测试员", e.getOwnerName());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals("tester", e.getCreateBy());
        }
    }

    @Test
    void 创建_守卫序与状态枚举() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("销售订单信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("订单号为必填项",
                    assertThrows(ServiceException.class, () -> service.create(orderCmd(" ", "经销商A", "2026-11-16"))).getMessage());
            assertEquals("经销商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(orderCmd("SO-001", " ", "2026-11-16"))).getMessage());
            assertEquals("订单日期为必填项",
                    assertThrows(ServiceException.class, () -> service.create(orderCmd("SO-001", "经销商A", " "))).getMessage());
            PartnerSellOrderCmd badStatus = orderCmd("SO-001", "经销商A", "2026-11-16");
            badStatus.setStatus("cancelled");
            assertEquals("订单状态非法",
                    assertThrows(ServiceException.class, () -> service.create(badStatus)).getMessage());
            PartnerSellOrderCmd confirmed = orderCmd("SO-002", "经销商A", "2026-11-16");
            confirmed.setStatus(" confirmed ");
            assertEquals("confirmed", repo.selectById(service.create(confirmed)).getStatus(), "status trim 后校验");
        }
    }

    @Test
    void 修改_部分更新与version乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(orderCmd("SO-001", "经销商A", "2026-11-16"));
            PartnerSellOrderCmd cmd = new PartnerSellOrderCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setAmount(bd("88"));
            cmd.setStatus(" ");
            service.update(cmd);
            FePartnerSellOrder e = repo.selectById(id);
            assertEquals(bd("88"), e.getAmount());
            assertEquals("pending", e.getStatus(), "status 传空白归一 pending");
            assertEquals("SO-001", e.getOrderNo(), "null 字段不改");
            assertEquals(2, e.getVersion());

            PartnerSellOrderCmd badStatus = new PartnerSellOrderCmd();
            badStatus.setId(id);
            badStatus.setVersion(2);
            badStatus.setStatus("cancelled");
            assertEquals("订单状态非法",
                    assertThrows(ServiceException.class, () -> service.update(badStatus)).getMessage());

            PartnerSellOrderCmd stale = new PartnerSellOrderCmd();
            stale.setId(id);
            stale.setVersion(1);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            repo.failNextUpdate = true;
            PartnerSellOrderCmd ok = new PartnerSellOrderCmd();
            ok.setId(id);
            ok.setVersion(2);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(ok)).getMessage());
        }
    }

    @Test
    void 修改删除详情_守卫序与越权() {
        Long foreignId;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(orderCmd("SO-F", "他人订单", "2026-11-16"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("销售订单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            assertEquals("销售订单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.detail(foreignId)).getMessage());

            PartnerSellOrderCmd cmd = new PartnerSellOrderCmd();
            cmd.setId(foreignId);
            cmd.setVersion(1);
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());

            assertEquals("请选择要删除的销售订单",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的销售订单",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long mine = service.create(orderCmd("SO-M", "我的订单", "2026-11-16"));
            assertNotNull(service.detail(mine));
            service.remove(List.of(mine));
            assertNull(repo.selectById(mine));
        }
    }

    @Test
    void 分页_归属收敛与归一() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(orderCmd("SO-M", "我的订单", "2026-11-16"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(orderCmd("SO-F", "他人订单", "2026-11-16"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerSellOrderQuery dept = new FePartnerSellOrderQuery();
            dept.setScope("dept");
            assertEquals(1, service.page(1, 10, dept).getTotal());
            FePartnerSellOrderQuery all = new FePartnerSellOrderQuery();
            all.setScope("all");
            assertEquals(1, service.page(1, 10, all).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerSellOrder> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerSellOrderQuery all = new FePartnerSellOrderQuery();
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

    private PartnerSellOrderCmd orderCmd(String orderNo, String dealer, String date) {
        PartnerSellOrderCmd cmd = new PartnerSellOrderCmd();
        cmd.setOrderNo(orderNo);
        cmd.setDealer(dealer);
        cmd.setDate(date);
        return cmd;
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeSellOrderRepository implements FePartnerSellOrderRepository {
        private final Map<Long, FePartnerSellOrder> rows = new LinkedHashMap<>();
        private long idSeq = 1300L;
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerSellOrder> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                   String keyword, String status, String sort, String orderDirection) {
            List<FePartnerSellOrder> alive = new ArrayList<>();
            for (FePartnerSellOrder o : rows.values()) {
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
        public FePartnerSellOrder selectById(Long id) {
            FePartnerSellOrder o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerSellOrder entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerSellOrder entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerSellOrder stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerSellOrder next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerSellOrder o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerSellOrder copy(FePartnerSellOrder s) {
            FePartnerSellOrder d = new FePartnerSellOrder();
            d.setId(s.getId());
            d.setOrderNo(s.getOrderNo());
            d.setDealer(s.getDealer());
            d.setAmount(s.getAmount());
            d.setDate(s.getDate());
            d.setStatus(s.getStatus());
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
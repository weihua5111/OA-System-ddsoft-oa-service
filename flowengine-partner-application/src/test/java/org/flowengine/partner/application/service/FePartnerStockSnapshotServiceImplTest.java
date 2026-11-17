package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerStockSnapshotCmd;
import org.flowengine.partner.application.service.impl.FePartnerStockSnapshotServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStockSnapshot;
import org.flowengine.partner.domain.query.FePartnerStockSnapshotQuery;
import org.flowengine.partner.domain.repository.FePartnerStockSnapshotRepository;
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
 * 库存快照应用服务契约口径测试（契约 04 卷 §4.3 stockSnapshot，owner 档）。
 * 钉住伙伴/必填守卫序、qty/value/agedDays 缺省 0、channelLevel 缺省空串（无 status 枚举）、
 * 部分更新 + version、越权 403、列表 mine/dept/all 收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerStockSnapshotServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "库存快照不存在或已删除";
    private static final String FORBIDDEN = "没有权限操作该库存快照";

    private final FakeRepository repo = new FakeRepository();
    private final FePartnerStockSnapshotServiceImpl service = new FePartnerStockSnapshotServiceImpl(repo);

    @Test
    void 新建_缺省值与守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("库存快照信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("请选择伙伴",
                    assertThrows(ServiceException.class, () -> service.create(new PartnerStockSnapshotCmd())).getMessage());
            PartnerStockSnapshotCmd cmd = cmd(101L, "2026-11", "SKU-A", "产品 A");
            cmd.setPeriod(null);
            assertEquals("期间为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setPeriod("2026-11");
            cmd.setSku(null);
            assertEquals("SKU 为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
            cmd.setSku("SKU-A");
            cmd.setProduct(null);
            assertEquals("产品名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());

            cmd.setProduct("产品 A");
            Long id = service.create(cmd);
            FePartnerStockSnapshot e = repo.selectById(id);
            assertEquals(0, e.getQty(), "qty 缺省 0");
            assertEquals(0, BigDecimal.ZERO.compareTo(e.getValue()), "value 缺省 0");
            assertEquals(0, e.getAgedDays(), "agedDays 缺省 0");
            assertEquals("", e.getChannelLevel(), "channelLevel 缺省空串");
            assertEquals(ME, e.getOwnerId());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
        }
    }

    @Test
    void 修改_部分更新与乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.create(cmd(101L, "2026-11", "SKU-A", "产品 A"));
            assertEquals("库存快照 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());

            PartnerStockSnapshotCmd partial = new PartnerStockSnapshotCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setQty(120);
            partial.setValue(new BigDecimal("45.6"));
            partial.setAgedDays(35);
            partial.setChannelLevel("L2");
            service.update(partial);
            FePartnerStockSnapshot after = repo.selectById(id);
            assertEquals(120, after.getQty());
            assertEquals(0, new BigDecimal("45.6").compareTo(after.getValue()));
            assertEquals(35, after.getAgedDays());
            assertEquals("L2", after.getChannelLevel());
            assertEquals("SKU-A", after.getSku(), "未传字段保持原值");
            assertEquals(2, after.getVersion());

            PartnerStockSnapshotCmd wrongVersion = new PartnerStockSnapshotCmd();
            wrongVersion.setId(id);
            wrongVersion.setVersion(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(wrongVersion)).getMessage());

            PartnerStockSnapshotCmd blankSku = new PartnerStockSnapshotCmd();
            blankSku.setId(id);
            blankSku.setVersion(2);
            blankSku.setSku(" ");
            assertEquals("SKU 为必填项",
                    assertThrows(ServiceException.class, () -> service.update(blankSku)).getMessage());

            PartnerStockSnapshotCmd conflict = new PartnerStockSnapshotCmd();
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
            assertEquals("库存快照 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的库存快照",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的库存快照",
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

            Long id = service.create(cmd(101L, "2026-11", "SKU-A", "产品 A"));
            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
    }

    @Test
    void 分页_三档收敛与降级() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            service.create(cmd(101L, "2026-11", "SKU-A", "产品 A"));
            seedOther();

            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerStockSnapshotQuery allQuery = new FePartnerStockSnapshotQuery();
            allQuery.setScope("all");
            assertEquals(1, service.page(1, 10, allQuery).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerStockSnapshot> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerStockSnapshotQuery allQuery = new FePartnerStockSnapshotQuery();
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

    private static PartnerStockSnapshotCmd cmd(Long partnerId, String period, String sku, String product) {
        PartnerStockSnapshotCmd cmd = new PartnerStockSnapshotCmd();
        cmd.setPartnerId(partnerId);
        cmd.setPeriod(period);
        cmd.setSku(sku);
        cmd.setProduct(product);
        return cmd;
    }

    private Long seedOther() {
        FePartnerStockSnapshot e = new FePartnerStockSnapshot();
        e.setPartnerId(102L);
        e.setPeriod("2026-11");
        e.setSku("SKU-B");
        e.setProduct("产品 B");
        e.setQty(0);
        e.setValue(BigDecimal.ZERO);
        e.setAgedDays(0);
        e.setChannelLevel("");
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

    private static final class FakeRepository implements FePartnerStockSnapshotRepository {
        private final Map<Long, FePartnerStockSnapshot> rows = new LinkedHashMap<>();
        private long idSeq = 2080L;
        boolean failNextUpdate;

        private List<FePartnerStockSnapshot> alive() {
            List<FePartnerStockSnapshot> result = new ArrayList<>();
            for (FePartnerStockSnapshot o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    result.add(copy(o));
                }
            }
            return result;
        }

        @Override
        public PageResult<FePartnerStockSnapshot> selectPage(int pageNum, int pageSize, FePartnerStockSnapshotQuery query) {
            List<FePartnerStockSnapshot> visible = new ArrayList<>();
            for (FePartnerStockSnapshot o : alive()) {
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
        public FePartnerStockSnapshot selectById(Long id) {
            FePartnerStockSnapshot o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerStockSnapshot entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerStockSnapshot entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerStockSnapshot stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerStockSnapshot next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerStockSnapshot o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerStockSnapshot copy(FePartnerStockSnapshot s) {
            FePartnerStockSnapshot d = new FePartnerStockSnapshot();
            d.setId(s.getId());
            d.setPartnerId(s.getPartnerId());
            d.setPeriod(s.getPeriod());
            d.setSku(s.getSku());
            d.setProduct(s.getProduct());
            d.setQty(s.getQty());
            d.setValue(s.getValue());
            d.setAgedDays(s.getAgedDays());
            d.setChannelLevel(s.getChannelLevel());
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
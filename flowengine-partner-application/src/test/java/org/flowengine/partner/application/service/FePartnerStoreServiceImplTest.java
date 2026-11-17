package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerStoreCmd;
import org.flowengine.partner.application.service.impl.FePartnerStoreServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStore;
import org.flowengine.partner.domain.query.FePartnerStoreQuery;
import org.flowengine.partner.domain.repository.FePartnerStoreRepository;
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
 * 门店档案应用服务契约口径测试（契约 03 卷通用资源 store / 附录 A.40，owner 档）。
 * 钉住必填守卫序（经销商/门店名称/城市）、area 缺省 0、status 缺省 open 与枚举校验、
 * 部分更新 + version 乐观锁、owner/dept/all 范围收敛。
 * 与专项 terminal_store（无 CRUD、运维导入）是不同资源，本档案提供完整通用 CRUD。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerStoreServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "门店档案不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该门店档案";

    private final FakeStoreRepository repo = new FakeStoreRepository();
    private final FePartnerStoreServiceImpl service = new FePartnerStoreServiceImpl(repo);

    @Test
    void 创建_默认值与登录归属() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerStoreCmd cmd = storeCmd(" 经销商A ", " 旗舰店 ", " 上海 ");
            Long id = service.create(cmd);
            FePartnerStore e = repo.selectById(id);
            assertNotNull(e);
            assertEquals("经销商A", e.getDealer());
            assertEquals("旗舰店", e.getName());
            assertEquals("上海", e.getCity());
            assertEquals(BigDecimal.ZERO, e.getArea(), "area 缺省 0");
            assertEquals("open", e.getStatus(), "status 缺省 open");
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
            assertEquals("门店档案信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("经销商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(storeCmd(" ", "旗舰店", "上海"))).getMessage());
            assertEquals("门店名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(storeCmd("经销商A", " ", "上海"))).getMessage());
            assertEquals("城市为必填项",
                    assertThrows(ServiceException.class, () -> service.create(storeCmd("经销商A", "旗舰店", " "))).getMessage());
            PartnerStoreCmd badStatus = storeCmd("经销商A", "旗舰店", "上海");
            badStatus.setStatus("normal");
            assertEquals("门店状态非法",
                    assertThrows(ServiceException.class, () -> service.create(badStatus)).getMessage(),
                    "档案状态枚举 open/closed/renovating，normal 非法");
            PartnerStoreCmd closed = storeCmd("经销商A", "旗舰店2", "上海");
            closed.setStatus(" closed ");
            assertEquals("closed", repo.selectById(service.create(closed)).getStatus(), "status trim 后校验");
        }
    }

    @Test
    void 修改_部分更新与version乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(storeCmd("经销商A", "旗舰店", "上海"));
            PartnerStoreCmd cmd = new PartnerStoreCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setArea(bd("120"));
            cmd.setStatus(" ");
            service.update(cmd);
            FePartnerStore e = repo.selectById(id);
            assertEquals(bd("120"), e.getArea());
            assertEquals("open", e.getStatus(), "status 传空白归一 open");
            assertEquals("旗舰店", e.getName(), "null 字段不改");
            assertEquals(2, e.getVersion());

            PartnerStoreCmd badStatus = new PartnerStoreCmd();
            badStatus.setId(id);
            badStatus.setVersion(2);
            badStatus.setStatus("normal");
            assertEquals("门店状态非法",
                    assertThrows(ServiceException.class, () -> service.update(badStatus)).getMessage());

            PartnerStoreCmd stale = new PartnerStoreCmd();
            stale.setId(id);
            stale.setVersion(1);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            PartnerStoreCmd noVersion = new PartnerStoreCmd();
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());
            repo.failNextUpdate = true;
            PartnerStoreCmd ok = new PartnerStoreCmd();
            ok.setId(id);
            ok.setVersion(2);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(ok)).getMessage());
        }
    }

    @Test
    void 修改删除详情_守卫序与越权() {
        Long foreignId;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(storeCmd("他人经销商", "他人门店", "广州"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("门店档案 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            assertEquals("门店档案 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.detail(foreignId)).getMessage());

            PartnerStoreCmd cmd = new PartnerStoreCmd();
            cmd.setId(foreignId);
            cmd.setVersion(1);
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());

            assertEquals("请选择要删除的门店档案",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的门店档案",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long mine = service.create(storeCmd("我的经销商", "我的门店", "上海"));
            assertNotNull(service.detail(mine));
            service.remove(List.of(mine));
            assertNull(repo.selectById(mine));
        }
    }

    @Test
    void 分页_归属收敛与归一() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(storeCmd("我的经销商", "我的门店", "上海"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(storeCmd("他人经销商", "他人门店", "广州"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerStoreQuery all = new FePartnerStoreQuery();
            all.setScope("all");
            assertEquals(1, service.page(1, 10, all).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerStore> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerStoreQuery all = new FePartnerStoreQuery();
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

    private PartnerStoreCmd storeCmd(String dealer, String name, String city) {
        PartnerStoreCmd cmd = new PartnerStoreCmd();
        cmd.setDealer(dealer);
        cmd.setName(name);
        cmd.setCity(city);
        return cmd;
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeStoreRepository implements FePartnerStoreRepository {
        private final Map<Long, FePartnerStore> rows = new LinkedHashMap<>();
        private long idSeq = 1600L;
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerStore> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                               String keyword, String status, String sort, String orderDirection) {
            List<FePartnerStore> alive = new ArrayList<>();
            for (FePartnerStore o : rows.values()) {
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
        public FePartnerStore selectById(Long id) {
            FePartnerStore o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerStore entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerStore entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerStore stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerStore next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerStore o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerStore copy(FePartnerStore s) {
            FePartnerStore d = new FePartnerStore();
            d.setId(s.getId());
            d.setDealer(s.getDealer());
            d.setName(s.getName());
            d.setCity(s.getCity());
            d.setArea(s.getArea());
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
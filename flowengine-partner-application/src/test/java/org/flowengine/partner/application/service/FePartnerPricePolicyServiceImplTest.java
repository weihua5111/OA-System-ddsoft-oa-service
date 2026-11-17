package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerPricePolicyCmd;
import org.flowengine.partner.application.service.impl.FePartnerPricePolicyServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPricePolicy;
import org.flowengine.partner.domain.query.FePartnerPricePolicyQuery;
import org.flowengine.partner.domain.repository.FePartnerPricePolicyRepository;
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
 * 价格政策应用服务契约口径测试（契约 03 卷通用资源 pricePolicy / 附录 A.36，company 档）。
 * 钉住产品必填、五价缺省 0、部分更新 + version 乐观锁、
 * company 档无归属列/无范围守卫/列表不收敛（跨分公司统一）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerPricePolicyServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "价格政策不存在或已删除";

    private final FakePricePolicyRepository repo = new FakePricePolicyRepository();
    private final FePartnerPricePolicyServiceImpl service = new FePartnerPricePolicyServiceImpl(repo);

    @Test
    void 创建_五价缺省0与trim() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerPricePolicyCmd cmd = policyCmd(" 产品X ");
            Long id = service.create(cmd);
            FePartnerPricePolicy e = repo.selectById(id);
            assertNotNull(e);
            assertEquals("产品X", e.getProduct());
            assertEquals(BigDecimal.ZERO, e.getFactory());
            assertEquals(BigDecimal.ZERO, e.getWholesale());
            assertEquals(BigDecimal.ZERO, e.getDistribution());
            assertEquals(BigDecimal.ZERO, e.getRetail());
            assertEquals(BigDecimal.ZERO, e.getMinPrice());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals("tester", e.getCreateBy());
        }
    }

    @Test
    void 创建_守卫序文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("价格政策信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("产品为必填项",
                    assertThrows(ServiceException.class, () -> service.create(policyCmd(" "))).getMessage());
        }
    }

    @Test
    void 修改_部分更新与version乐观锁() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerPricePolicyCmd create = policyCmd("产品X");
            create.setFactory(bd("100"));
            Long id = service.create(create);

            PartnerPricePolicyCmd cmd = new PartnerPricePolicyCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setRetail(bd("150"));
            service.update(cmd);
            FePartnerPricePolicy e = repo.selectById(id);
            assertEquals(bd("150"), e.getRetail());
            assertEquals(bd("100"), e.getFactory(), "null 字段不改");
            assertEquals("产品X", e.getProduct());
            assertEquals(2, e.getVersion());

            PartnerPricePolicyCmd stale = new PartnerPricePolicyCmd();
            stale.setId(id);
            stale.setVersion(1);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            PartnerPricePolicyCmd noVersion = new PartnerPricePolicyCmd();
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());
            PartnerPricePolicyCmd blankProduct = new PartnerPricePolicyCmd();
            blankProduct.setId(id);
            blankProduct.setVersion(2);
            blankProduct.setProduct(" ");
            assertEquals("产品为必填项",
                    assertThrows(ServiceException.class, () -> service.update(blankProduct)).getMessage());

            repo.failNextUpdate = true;
            PartnerPricePolicyCmd ok = new PartnerPricePolicyCmd();
            ok.setId(id);
            ok.setVersion(2);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(ok)).getMessage());
        }
    }

    @Test
    void company档_无归属守卫_他人可操作() {
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            id = service.create(policyCmd("产品X"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            assertNotNull(service.detail(id), "company 档无范围守卫");
            PartnerPricePolicyCmd cmd = new PartnerPricePolicyCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setMinPrice(bd("80"));
            service.update(cmd);
            assertEquals(bd("80"), repo.selectById(id).getMinPrice());
            service.remove(List.of(id));
            assertNull(repo.selectById(id));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("价格政策 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            assertEquals("价格政策 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("请选择要删除的价格政策",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的价格政策",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());
        }
    }

    @Test
    void 分页_不收敛与归一() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(policyCmd("产品X"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(policyCmd("产品Y"));
            assertEquals(2, service.page(1, 10, null).getTotal(), "company 档任何人看全量");
            PageResult<FePartnerPricePolicy> capped = service.page(0, 9999, new FePartnerPricePolicyQuery());
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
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

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private PartnerPricePolicyCmd policyCmd(String product) {
        PartnerPricePolicyCmd cmd = new PartnerPricePolicyCmd();
        cmd.setProduct(product);
        return cmd;
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    // ==================== fake 仓储 ====================

    private static final class FakePricePolicyRepository implements FePartnerPricePolicyRepository {
        private final Map<Long, FePartnerPricePolicy> rows = new LinkedHashMap<>();
        private long idSeq = 1200L;
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerPricePolicy> page(Integer pageNum, Integer pageSize, String keyword,
                                                     String sort, String orderDirection) {
            List<FePartnerPricePolicy> alive = new ArrayList<>();
            for (FePartnerPricePolicy o : rows.values()) {
                if (!"1".equals(o.getDelFlag())) {
                    alive.add(copy(o));
                }
            }
            return slice(alive, pageNum, pageSize);
        }

        @Override
        public FePartnerPricePolicy selectById(Long id) {
            FePartnerPricePolicy o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public Long insert(FePartnerPricePolicy entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerPricePolicy entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerPricePolicy stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerPricePolicy next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerPricePolicy o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerPricePolicy copy(FePartnerPricePolicy s) {
            FePartnerPricePolicy d = new FePartnerPricePolicy();
            d.setId(s.getId());
            d.setProduct(s.getProduct());
            d.setFactory(s.getFactory());
            d.setWholesale(s.getWholesale());
            d.setDistribution(s.getDistribution());
            d.setRetail(s.getRetail());
            d.setMinPrice(s.getMinPrice());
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
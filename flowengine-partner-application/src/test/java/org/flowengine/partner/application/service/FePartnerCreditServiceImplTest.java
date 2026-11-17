package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerCreditCmd;
import org.flowengine.partner.application.service.impl.FePartnerCreditServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerChannelOrder;
import org.flowengine.partner.domain.entity.FePartnerCredit;
import org.flowengine.partner.domain.query.FePartnerCreditQuery;
import org.flowengine.partner.domain.repository.FePartnerChannelOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerCreditRepository;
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
 * 授信台账应用服务契约口径测试（契约 03 卷通用资源 credit / 附录 A.35 + §3.5 occupied，owner 档）。
 * 钉住必填守卫序、一伙伴一行查重（create 与 update 变更 partnerId）、
 * terms/status 缺省与枚举校验、部分更新 + version 乐观锁、occupied=open 渠道订单合计。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerCreditServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final Long P1 = 90001L;
    private static final Long P2 = 90002L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "授信台账不存在或已删除";
    private static final String SCOPE_DENIED = "没有权限操作该授信台账";
    private static final String DUPLICATE_MSG = "该伙伴已存在授信台账，一个伙伴只允许一行";

    private final FakeCreditRepository repo = new FakeCreditRepository();
    private final FakeChannelOrderRepository orderRepo = new FakeChannelOrderRepository();
    private final FePartnerCreditServiceImpl service = new FePartnerCreditServiceImpl(repo, orderRepo);

    @Test
    void 创建_默认值与登录归属() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerCreditCmd cmd = creditCmd(P1, " 经销商A ");
            Long id = service.create(cmd);
            FePartnerCredit e = repo.selectById(id);
            assertNotNull(e);
            assertEquals(P1, e.getPartnerId());
            assertEquals("经销商A", e.getDealer());
            assertEquals(BigDecimal.ZERO, e.getLimit(), "limit 缺省 0");
            assertEquals(BigDecimal.ZERO, e.getUsed(), "used 缺省 0");
            assertEquals("月结30", e.getTerms(), "terms 缺省月结30");
            assertEquals("normal", e.getStatus(), "status 缺省 normal");
            assertEquals(ME, e.getOwnerId());
            assertEquals("测试员", e.getOwnerName());
            assertEquals(MY_DEPT, e.getDeptId());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals("tester", e.getCreateBy());
        }
    }

    @Test
    void 创建_守卫序与一伙伴一行() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("授信台账信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            assertEquals("经销商名称为必填项",
                    assertThrows(ServiceException.class, () -> service.create(creditCmd(P1, " "))).getMessage());

            service.create(creditCmd(P1, "经销商A"));
            assertEquals(DUPLICATE_MSG,
                    assertThrows(ServiceException.class, () -> service.create(creditCmd(P1, "经销商A再开"))).getMessage());

            PartnerCreditCmd badStatus = creditCmd(P2, "经销商B");
            badStatus.setStatus("frozen");
            assertEquals("授信状态非法",
                    assertThrows(ServiceException.class, () -> service.create(badStatus)).getMessage());
            PartnerCreditCmd warning = creditCmd(P2, "经销商B");
            warning.setStatus(" warning ");
            Long id = service.create(warning);
            assertEquals("warning", repo.selectById(id).getStatus(), "status trim 后校验");

            // partnerId 空不查重：允许多行
            assertNotNull(service.create(creditCmd(null, "散户甲")));
            assertNotNull(service.create(creditCmd(null, "散户乙")));
        }
    }

    @Test
    void 修改_部分更新与缺省归一() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(creditCmd(P1, "经销商A"));
            PartnerCreditCmd cmd = new PartnerCreditCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setLimit(bd("200"));
            cmd.setTerms(" ");
            cmd.setStatus(" ");
            service.update(cmd);
            FePartnerCredit e = repo.selectById(id);
            assertEquals(bd("200"), e.getLimit());
            assertEquals(BigDecimal.ZERO, e.getUsed(), "null 字段不改");
            assertEquals("月结30", e.getTerms(), "terms 传空白归一月结30");
            assertEquals("normal", e.getStatus(), "status 传空白归一 normal");
            assertEquals(2, e.getVersion());

            PartnerCreditCmd badStatus = new PartnerCreditCmd();
            badStatus.setId(id);
            badStatus.setVersion(2);
            badStatus.setStatus("frozen");
            assertEquals("授信状态非法",
                    assertThrows(ServiceException.class, () -> service.update(badStatus)).getMessage());

            PartnerCreditCmd stale = new PartnerCreditCmd();
            stale.setId(id);
            stale.setVersion(1);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            repo.failNextUpdate = true;
            PartnerCreditCmd ok = new PartnerCreditCmd();
            ok.setId(id);
            ok.setVersion(2);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(ok)).getMessage());
        }
    }

    @Test
    void 修改_变更partnerId查重_同值不查() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id1 = service.create(creditCmd(P1, "经销商A"));
            Long id2 = service.create(creditCmd(P2, "经销商B"));

            PartnerCreditCmd dup = new PartnerCreditCmd();
            dup.setId(id2);
            dup.setVersion(1);
            dup.setPartnerId(P1);
            assertEquals(DUPLICATE_MSG, assertThrows(ServiceException.class, () -> service.update(dup)).getMessage());

            PartnerCreditCmd same = new PartnerCreditCmd();
            same.setId(id1);
            same.setVersion(1);
            same.setPartnerId(P1);
            service.update(same);
            assertEquals(P1, repo.selectById(id1).getPartnerId(), "同 partnerId 不触发查重");

            PartnerCreditCmd move = new PartnerCreditCmd();
            move.setId(id2);
            move.setVersion(1);
            move.setPartnerId(90003L);
            service.update(move);
            assertEquals(90003L, repo.selectById(id2).getPartnerId());
        }
    }

    @Test
    void 修改删除详情_守卫序与越权() {
        Long foreignId;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(creditCmd(P2, "他人台账"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("授信台账 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
            assertEquals("授信台账 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
            assertEquals(NOT_FOUND, assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.detail(foreignId)).getMessage());

            PartnerCreditCmd cmd = new PartnerCreditCmd();
            cmd.setId(foreignId);
            cmd.setVersion(1);
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());

            assertEquals("请选择要删除的授信台账",
                    assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
            assertEquals("请选择要删除的授信台账",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(999999L))).getMessage());

            Long mine = service.create(creditCmd(P1, "我的台账"));
            assertNotNull(service.detail(mine));
            service.remove(List.of(mine));
            assertNull(repo.selectById(mine));
            // 逻辑删后同伙伴可再开
            assertNotNull(service.create(creditCmd(P1, "重开台账")));
        }
    }

    @Test
    void 占用_open渠道订单合计() {
        orderRepo.seed(P1, "10", "open");
        orderRepo.seed(P1, "20", "open");
        orderRepo.seed(P1, "5", "settled");
        orderRepo.seed(P2, "99", "open");
        assertEquals(bd("30"), service.occupied(P1), "只算 open");
        assertEquals(bd("99"), service.occupied(P2));
        assertEquals(BigDecimal.ZERO, service.occupied(999999L), "无行返回 0");
        assertEquals("伙伴 id 不能为空",
                assertThrows(ServiceException.class, () -> service.occupied(null)).getMessage());
    }

    @Test
    void 分页_归属收敛与归一() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(creditCmd(P1, "我的台账"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(creditCmd(P2, "他人台账"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerCreditQuery all = new FePartnerCreditQuery();
            all.setScope("all");
            assertEquals(1, service.page(1, 10, all).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerCredit> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerCreditQuery all = new FePartnerCreditQuery();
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

    private PartnerCreditCmd creditCmd(Long partnerId, String dealer) {
        PartnerCreditCmd cmd = new PartnerCreditCmd();
        cmd.setPartnerId(partnerId);
        cmd.setDealer(dealer);
        return cmd;
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeCreditRepository implements FePartnerCreditRepository {
        private final Map<Long, FePartnerCredit> rows = new LinkedHashMap<>();
        private long idSeq = 1100L;
        boolean failNextUpdate;

        @Override
        public PageResult<FePartnerCredit> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                String keyword, String status, Long partnerId,
                                                String sort, String orderDirection) {
            List<FePartnerCredit> alive = new ArrayList<>();
            for (FePartnerCredit o : rows.values()) {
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
        public FePartnerCredit selectById(Long id) {
            FePartnerCredit o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public FePartnerCredit selectByPartnerId(Long partnerId) {
            for (FePartnerCredit o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && partnerId.equals(o.getPartnerId())) {
                    return copy(o);
                }
            }
            return null;
        }

        @Override
        public Long insert(FePartnerCredit entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerCredit entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerCredit stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerCredit next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerCredit o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        private static FePartnerCredit copy(FePartnerCredit s) {
            FePartnerCredit d = new FePartnerCredit();
            d.setId(s.getId());
            d.setPartnerId(s.getPartnerId());
            d.setDealer(s.getDealer());
            d.setLimit(s.getLimit());
            d.setUsed(s.getUsed());
            d.setTerms(s.getTerms());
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

    private static final class FakeChannelOrderRepository implements FePartnerChannelOrderRepository {
        private final List<FePartnerChannelOrder> rows = new ArrayList<>();

        void seed(Long partnerId, String amount, String settleStatus) {
            FePartnerChannelOrder o = new FePartnerChannelOrder();
            o.setPartnerId(partnerId);
            o.setAmount(bd(amount));
            o.setSettleStatus(settleStatus);
            o.setDelFlag("0");
            rows.add(o);
        }

        @Override
        public BigDecimal sumOpenAmountByPartnerId(Long partnerId) {
            BigDecimal sum = BigDecimal.ZERO;
            for (FePartnerChannelOrder o : rows) {
                if (!"1".equals(o.getDelFlag()) && partnerId.equals(o.getPartnerId())
                        && "open".equals(o.getSettleStatus()) && o.getAmount() != null) {
                    sum = sum.add(o.getAmount());
                }
            }
            return sum;
        }

        @Override
        public FePartnerChannelOrder selectById(Long id) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public List<FePartnerChannelOrder> selectByAuthIdAndSettleStatus(Long authId, String settleStatus) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public long countAll() {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public Long insert(FePartnerChannelOrder entity) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public int update(FePartnerChannelOrder entity) {
            throw new UnsupportedOperationException("本测试未触及");
        }
    }
}
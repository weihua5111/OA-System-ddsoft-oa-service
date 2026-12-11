package org.flowengine.crm.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.CustomerCmd;
import org.flowengine.crm.application.cmd.CustomerMergeCmd;
import org.flowengine.crm.application.cmd.CustomerToPublicCmd;
import org.flowengine.crm.application.cmd.CustomerTransferCmd;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.query.CustomerQuery;
import org.flowengine.crm.domain.repository.FeCrmContactRepository;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.flowengine.crm.domain.repository.FeCrmFollowupRepository;
import org.flowengine.domain.model.common.PageResult;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 客户主数据纯规则的行为锁定测试（重构前先写先绿）。
 *
 * <p>锁定对象是 CustomerApplicationService 里六条不依赖仓储/登录态的规则
 * 在公共入口上的<b>当前</b>表现：枚举白名单的校验顺序与文案、创建缺省、
 * 保护期起始日落定、流失时间维护、保护期守卫（含到期日边界）、可删范围判定。
 * 规则搬进 FeCrmCustomer 后本文件一行不改，仍须全绿。
 *
 * <p>仓储用内存替身（同名唯一性、排除自身、逻辑删除都按端口注释的口径实现），
 * 登录态用 LoginHelper 静态桩；流水服务只验证不炸，不锁其内容。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class CustomerPureRuleBehaviorLockTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long CUSTOMER_ID = 100L;

    private final InMemoryCustomerRepository customerRepository = new InMemoryCustomerRepository();

    @Mock
    private FeCrmContactRepository contactRepository;

    @Mock
    private FeCrmFollowupRepository followupRepository;

    @Mock
    private CrmBizChangeLogApplicationService bizChangeLogApplicationService;

    @Mock
    private CustomerOwnershipApplicationService customerOwnershipApplicationService;

    private CustomerApplicationService service() {
        return new CustomerApplicationService(customerRepository, contactRepository, followupRepository,
                bizChangeLogApplicationService, customerOwnershipApplicationService);
    }

    private static void asLogin(boolean superAdmin, Long userId, Long deptId, Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, invocation -> {
            String method = invocation.getMethod().getName();
            switch (method) {
                case "isSuperAdmin":
                    return superAdmin;
                case "getUserId":
                    return userId;
                case "getDeptId":
                    return deptId;
                case "getNickName":
                    return userId == null ? null : "张三";
                case "getUsername":
                    return userId == null ? null : "zhangsan";
                case "getDeptName":
                    return deptId == null ? null : "销售部";
                default:
                    return null;
            }
        })) {
            action.run();
        }
    }

    /** 内存替身：按端口注释实现同名计数（排除自身）、逻辑删除与批量查保持入参顺序 */
    private static final class InMemoryCustomerRepository implements FeCrmCustomerRepository {
        private final Map<Long, FeCrmCustomer> store = new LinkedHashMap<>();
        private long seq = 9000L;

        @Override
        public FeCrmCustomer selectById(Long id) {
            return store.get(id);
        }

        @Override
        public List<FeCrmCustomer> selectByIds(List<Long> ids) {
            List<FeCrmCustomer> result = new ArrayList<>();
            for (Long id : ids) {
                FeCrmCustomer row = store.get(id);
                if (row != null) {
                    result.add(row);
                }
            }
            return result;
        }

        @Override
        public PageResult<FeCrmCustomer> selectPage(int pageNum, int pageSize, CustomerQuery query) {
            throw new UnsupportedOperationException("分页不在本组用例路径上");
        }

        @Override
        public List<FeCrmCustomer> selectList(CustomerQuery query) {
            return new ArrayList<>(store.values());
        }

        @Override
        public FeCrmCustomer selectByCustomerName(String customerName) {
            return store.values().stream()
                    .filter(c -> Objects.equals(c.getCustomerName(), customerName))
                    .findFirst().orElse(null);
        }

        @Override
        public Long insert(FeCrmCustomer entity) {
            if (entity.getId() == null) {
                entity.setId(++seq);
            }
            store.put(entity.getId(), entity);
            return entity.getId();
        }

        @Override
        public int update(FeCrmCustomer entity) {
            store.put(entity.getId(), entity);
            return 1;
        }

        @Override
        public int updateBatch(List<FeCrmCustomer> entities) {
            entities.forEach(this::update);
            return entities.size();
        }

        @Override
        public int deleteById(Long id) {
            return store.remove(id) == null ? 0 : 1;
        }

        @Override
        public long countByCustomerName(String customerName, Long excludeId) {
            return store.values().stream()
                    .filter(c -> Objects.equals(c.getCustomerName(), customerName))
                    .filter(c -> excludeId == null || !excludeId.equals(c.getId()))
                    .count();
        }

        @Override
        public int updateTopFlag(List<Long> ids, String flag) {
            ids.forEach(id -> {
                FeCrmCustomer row = store.get(id);
                if (row != null) {
                    row.setIsTop(flag);
                }
            });
            return ids.size();
        }
    }

    /** 库里一条正常的「我的客户」：潜在、非公海、非垃圾、无保护 */
    private FeCrmCustomer seed() {
        FeCrmCustomer customer = new FeCrmCustomer()
                .setId(CUSTOMER_ID)
                .setCustomerNo("KH1")
                .setCustomerName("测试客户")
                .setCustomerType("enterprise")
                .setLevel(3)
                .setStatus("potential")
                .setOwnerId(ME)
                .setOwnerName("张三")
                .setDeptId(MY_DEPT)
                .setDeptName("销售部")
                .setTeam("[]")
                .setIsPublic("0")
                .setIsKey("0")
                .setProtectFlag("0")
                .setIsTrash("0")
                .setFollowupCount(0)
                .setDealCount(0)
                .setTotalAmount(BigDecimal.ZERO)
                .setDelFlag("0");
        customerRepository.insert(customer);
        return customer;
    }

    private CustomerCmd createCmd(String name) {
        CustomerCmd cmd = new CustomerCmd();
        cmd.setCustomerName(name);
        return cmd;
    }

    private CustomerCmd updateCmd(String name) {
        CustomerCmd cmd = createCmd(name);
        cmd.setId(CUSTOMER_ID);
        return cmd;
    }

    private static String messageOf(Runnable action) {
        return assertThrows(ServiceException.class, action::run).getMessage();
    }

    // ---------- 创建：入口校验与缺省 ----------

    @Test
    void 创建_空命令_报客户信息不能为空() {
        assertEquals("客户信息不能为空", messageOf(() -> service().create(null)));
    }

    @Test
    void 创建_空白名称_报客户名称不能为空() {
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("客户名称不能为空", messageOf(() -> service().create(createCmd("   ")))));
    }

    @Test
    void 创建_未传可选字段_落既定缺省() {
        asLogin(false, ME, MY_DEPT, () -> {
            Long id = service().create(createCmd("缺省客户"));
            FeCrmCustomer saved = customerRepository.selectById(id);
            assertEquals("enterprise", saved.getCustomerType());
            assertEquals(3, saved.getLevel());
            assertEquals("potential", saved.getStatus());
            assertEquals("[]", saved.getTeam());
            assertEquals("0", saved.getIsPublic());
            assertEquals("0", saved.getIsKey());
            assertEquals("0", saved.getProtectFlag());
            assertEquals("0", saved.getIsTrash());
            assertEquals("0", saved.getDelFlag());
            assertEquals(0, saved.getFollowupCount());
            assertEquals(0, saved.getDealCount());
            assertEquals(BigDecimal.ZERO, saved.getTotalAmount());
            assertNull(saved.getLastFollowupTime());
            assertNull(saved.getProtectStartDate());
            assertTrue(saved.getCustomerNo().startsWith("KH"));
        });
    }

    @Test
    void 创建_未指定归属_落当前登录人() {
        asLogin(false, ME, MY_DEPT, () -> {
            Long id = service().create(createCmd("归属客户"));
            FeCrmCustomer saved = customerRepository.selectById(id);
            assertEquals(ME, saved.getOwnerId());
            assertEquals("张三", saved.getOwnerName());
            assertEquals(MY_DEPT, saved.getDeptId());
            assertEquals("销售部", saved.getDeptName());
        });
    }

    @Test
    void 创建_无登录态且未指定归属_报归属人不能为空() {
        asLogin(false, null, null, () ->
                assertEquals("客户归属人不能为空", messageOf(() -> service().create(createCmd("无主客户")))));
    }

    @Test
    void 创建_同名客户_报名称已存在() {
        seed();
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("客户名称「测试客户」已存在，请换一个",
                        messageOf(() -> service().create(createCmd("测试客户")))));
    }

    // ---------- 创建：枚举白名单的顺序与文案 ----------

    @Test
    void 创建_类型与状态同时非法_先报类型() {
        CustomerCmd cmd = createCmd("非法枚举");
        cmd.setCustomerType("bogus");
        cmd.setStatus("bogus");
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("客户类型取值不合法", messageOf(() -> service().create(cmd))));
    }

    @Test
    void 创建_状态与星级同时非法_先报状态() {
        CustomerCmd cmd = createCmd("非法枚举");
        cmd.setStatus("bogus");
        cmd.setLevel(9);
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("客户状态取值不合法", messageOf(() -> service().create(cmd))));
    }

    @Test
    void 创建_星级越界_报星级范围() {
        CustomerCmd cmd = createCmd("越界星级");
        cmd.setLevel(0);
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("客户星级只能是 1~5", messageOf(() -> service().create(cmd))));
        CustomerCmd cmd6 = createCmd("越界星级");
        cmd6.setLevel(6);
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("客户星级只能是 1~5", messageOf(() -> service().create(cmd6))));
    }

    // ---------- 创建：保护期起始日 ----------

    @Test
    void 创建_开保护未传起始日_默认今天() {
        CustomerCmd cmd = createCmd("保护客户");
        cmd.setProtectFlag(true);
        asLogin(false, ME, MY_DEPT, () -> {
            Long id = service().create(cmd);
            assertEquals(LocalDate.now(), customerRepository.selectById(id).getProtectStartDate());
        });
    }

    @Test
    void 创建_开保护显式传起始日_以客户端为准() {
        CustomerCmd cmd = createCmd("保护客户");
        cmd.setProtectFlag(true);
        cmd.setProtectStartDate(LocalDate.of(2026, 10, 1));
        asLogin(false, ME, MY_DEPT, () -> {
            Long id = service().create(cmd);
            assertEquals(LocalDate.of(2026, 10, 1), customerRepository.selectById(id).getProtectStartDate());
        });
    }

    @Test
    void 创建_关保护即使传了起始日_也清空() {
        CustomerCmd cmd = createCmd("无保护客户");
        cmd.setProtectFlag(false);
        cmd.setProtectStartDate(LocalDate.of(2026, 10, 1));
        asLogin(false, ME, MY_DEPT, () -> {
            Long id = service().create(cmd);
            assertNull(customerRepository.selectById(id).getProtectStartDate());
        });
    }

    // ---------- 编辑：流失时间维护 ----------

    @Test
    void 编辑_状态转为已流失_记下流失时间() {
        seed();
        LocalDateTime before = LocalDateTime.now();
        asLogin(true, ME, MY_DEPT, () -> {
            CustomerCmd cmd = updateCmd("测试客户");
            cmd.setStatus("lost");
            service().update(cmd);
        });
        LocalDateTime lostTime = customerRepository.selectById(CUSTOMER_ID).getLostTime();
        assertNotNull(lostTime);
        assertFalse(lostTime.isBefore(before));
        assertFalse(lostTime.isAfter(LocalDateTime.now()));
    }

    @Test
    void 编辑_已流失改已流失_保留原流失时间() {
        FeCrmCustomer seeded = seed();
        seeded.setStatus("lost");
        seeded.setLostTime(LocalDateTime.of(2026, 1, 1, 8, 0));
        asLogin(true, ME, MY_DEPT, () -> {
            CustomerCmd cmd = updateCmd("测试客户");
            cmd.setStatus("lost");
            service().update(cmd);
        });
        assertEquals(LocalDateTime.of(2026, 1, 1, 8, 0),
                customerRepository.selectById(CUSTOMER_ID).getLostTime());
    }

    @Test
    void 编辑_已流失改回成交_清掉流失时间() {
        FeCrmCustomer seeded = seed();
        seeded.setStatus("lost");
        seeded.setLostTime(LocalDateTime.of(2026, 1, 1, 8, 0));
        asLogin(true, ME, MY_DEPT, () -> {
            CustomerCmd cmd = updateCmd("测试客户");
            cmd.setStatus("active");
            service().update(cmd);
        });
        assertNull(customerRepository.selectById(CUSTOMER_ID).getLostTime());
    }

    // ---------- 编辑：保护期起始日联动 ----------

    @Test
    void 编辑_保护中继续保护_沿用原起始日() {
        FeCrmCustomer seeded = seed();
        seeded.setProtectFlag("1");
        seeded.setProtectStartDate(LocalDate.of(2026, 1, 1));
        seeded.setProtectExpireDate(LocalDate.of(2027, 1, 1));
        asLogin(true, ME, MY_DEPT, () -> {
            CustomerCmd cmd = updateCmd("测试客户");
            cmd.setProtectFlag(true);
            service().update(cmd);
        });
        assertEquals(LocalDate.of(2026, 1, 1),
                customerRepository.selectById(CUSTOMER_ID).getProtectStartDate());
    }

    @Test
    void 编辑_关闭保护_清空起始日() {
        FeCrmCustomer seeded = seed();
        seeded.setProtectFlag("1");
        seeded.setProtectStartDate(LocalDate.of(2026, 1, 1));
        asLogin(true, ME, MY_DEPT, () -> {
            CustomerCmd cmd = updateCmd("测试客户");
            cmd.setProtectFlag(false);
            service().update(cmd);
        });
        assertNull(customerRepository.selectById(CUSTOMER_ID).getProtectStartDate());
    }

    @Test
    void 编辑_新开保护未传起始日_补今天() {
        seed();
        asLogin(true, ME, MY_DEPT, () -> {
            CustomerCmd cmd = updateCmd("测试客户");
            cmd.setProtectFlag(true);
            service().update(cmd);
        });
        assertEquals(LocalDate.now(), customerRepository.selectById(CUSTOMER_ID).getProtectStartDate());
    }

    @Test
    void 编辑_非法状态_文案与创建一致() {
        seed();
        asLogin(true, ME, MY_DEPT, () -> {
            CustomerCmd cmd = updateCmd("测试客户");
            cmd.setStatus("bogus");
            assertEquals("客户状态取值不合法", messageOf(() -> service().update(cmd)));
        });
    }

    // ---------- 删除：守卫顺序与文案 ----------

    @Test
    void 删除_非管理员_先报管理员限制即使客户在保护期() {
        FeCrmCustomer seeded = seed();
        seeded.setProtectFlag("1");
        seeded.setProtectExpireDate(LocalDate.of(2027, 6, 30));
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("只有管理员可以删除客户", messageOf(() -> service().remove(CUSTOMER_ID))));
    }

    @Test
    void 删除_管理员删保护期客户_报保护期文案() {
        FeCrmCustomer seeded = seed();
        seeded.setProtectFlag("1");
        seeded.setProtectExpireDate(LocalDate.of(2027, 6, 30));
        asLogin(true, ME, MY_DEPT, () ->
                assertEquals("客户处于保护期（至 2027-06-30），不能删除",
                        messageOf(() -> service().remove(CUSTOMER_ID))));
    }

    @Test
    void 删除_活跃客户_报垃圾客户限制并带状态中文名() {
        FeCrmCustomer seeded = seed();
        seeded.setStatus("following");
        asLogin(true, ME, MY_DEPT, () ->
                assertEquals("只有垃圾客户可以删除，该客户当前状态为「跟进中」",
                        messageOf(() -> service().remove(CUSTOMER_ID))));
    }

    @Test
    void 删除_未知状态码_报错直接带原始码() {
        FeCrmCustomer seeded = seed();
        seeded.setStatus("weird");
        asLogin(true, ME, MY_DEPT, () ->
                assertEquals("只有垃圾客户可以删除，该客户当前状态为「weird」",
                        messageOf(() -> service().remove(CUSTOMER_ID))));
    }

    @Test
    void 删除_状态为空_报未知() {
        FeCrmCustomer seeded = seed();
        seeded.setStatus(null);
        asLogin(true, ME, MY_DEPT, () ->
                assertEquals("只有垃圾客户可以删除，该客户当前状态为「未知」",
                        messageOf(() -> service().remove(CUSTOMER_ID))));
    }

    @Test
    void 删除_已流失但在公海_报公海不可删() {
        FeCrmCustomer seeded = seed();
        seeded.setStatus("lost");
        seeded.setIsPublic("1");
        asLogin(true, ME, MY_DEPT, () ->
                assertEquals("公海中的客户不可删除", messageOf(() -> service().remove(CUSTOMER_ID))));
    }

    @Test
    void 删除_已流失非公海_放行() {
        FeCrmCustomer seeded = seed();
        seeded.setStatus("lost");
        asLogin(true, ME, MY_DEPT, () -> service().remove(CUSTOMER_ID));
        assertNull(customerRepository.selectById(CUSTOMER_ID));
    }

    @Test
    void 删除_垃圾池成员即使状态潜在_放行() {
        FeCrmCustomer seeded = seed();
        seeded.setIsTrash("1");
        asLogin(true, ME, MY_DEPT, () -> service().remove(CUSTOMER_ID));
        assertNull(customerRepository.selectById(CUSTOMER_ID));
    }

    // ---------- 保护期：到期日边界与各入口文案 ----------

    @Test
    void 保护期_到期日是今天_仍在保护() {
        FeCrmCustomer seeded = seed();
        seeded.setProtectFlag("1");
        seeded.setProtectExpireDate(LocalDate.now());
        asLogin(true, ME, MY_DEPT, () ->
                assertEquals("客户处于保护期（至 " + LocalDate.now() + "），不能移入公海",
                        messageOf(() -> service().toPublic(CUSTOMER_ID, null))));
    }

    @Test
    void 保护期_到期日是昨天_不再保护() {
        FeCrmCustomer seeded = seed();
        seeded.setProtectFlag("1");
        seeded.setProtectExpireDate(LocalDate.now().minusDays(1));
        asLogin(true, ME, MY_DEPT, () -> service().toPublic(CUSTOMER_ID, null));
        assertEquals("1", customerRepository.selectById(CUSTOMER_ID).getIsPublic());
    }

    @Test
    void 保护期_未写到期日_不在保护期() {
        FeCrmCustomer seeded = seed();
        seeded.setProtectFlag("1");
        asLogin(true, ME, MY_DEPT, () -> service().toPublic(CUSTOMER_ID, null));
        assertEquals("1", customerRepository.selectById(CUSTOMER_ID).getIsPublic());
    }

    @Test
    void 保护期_保护位关闭_即使有未来到期日也放行() {
        FeCrmCustomer seeded = seed();
        seeded.setProtectFlag("0");
        seeded.setProtectExpireDate(LocalDate.now().plusYears(1));
        asLogin(true, ME, MY_DEPT, () -> service().toPublic(CUSTOMER_ID, null));
        assertEquals("1", customerRepository.selectById(CUSTOMER_ID).getIsPublic());
    }

    @Test
    void 保护期_转移入口_文案是不能转移() {
        FeCrmCustomer seeded = seed();
        seeded.setProtectFlag("1");
        seeded.setProtectExpireDate(LocalDate.of(2027, 6, 30));
        CustomerTransferCmd cmd = new CustomerTransferCmd();
        cmd.setOwnerId(8002L);
        asLogin(true, ME, MY_DEPT, () ->
                assertEquals("客户处于保护期（至 2027-06-30），不能转移",
                        messageOf(() -> service().transfer(CUSTOMER_ID, cmd))));
    }

    @Test
    void 保护期_移入垃圾池入口_文案是不能移入垃圾池() {
        FeCrmCustomer seeded = seed();
        seeded.setProtectFlag("1");
        seeded.setProtectExpireDate(LocalDate.of(2027, 6, 30));
        asLogin(true, ME, MY_DEPT, () ->
                assertEquals("客户处于保护期（至 2027-06-30），不能移入垃圾池",
                        messageOf(() -> service().trash(CUSTOMER_ID, null))));
    }

    @Test
    void 保护期_合并入口_源客户受保护报不能合并() {
        seed();
        FeCrmCustomer source = new FeCrmCustomer()
                .setId(200L)
                .setCustomerName("被合并客户")
                .setOwnerId(ME)
                .setProtectFlag("1")
                .setProtectExpireDate(LocalDate.of(2027, 6, 30));
        customerRepository.insert(source);
        CustomerMergeCmd cmd = new CustomerMergeCmd();
        cmd.setTargetId(CUSTOMER_ID);
        cmd.setSourceIds(List.of(200L));
        asLogin(true, ME, MY_DEPT, () ->
                assertEquals("客户处于保护期（至 2027-06-30），不能合并",
                        messageOf(() -> service().merge(cmd))));
    }

    @Test
    void 垃圾池_已在池中_报已在垃圾客户池() {
        FeCrmCustomer seeded = seed();
        seeded.setIsTrash("1");
        asLogin(true, ME, MY_DEPT, () ->
                assertEquals("该客户已在垃圾客户池中",
                        messageOf(() -> service().trash(CUSTOMER_ID, null))));
    }
}
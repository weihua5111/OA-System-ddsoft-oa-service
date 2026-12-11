package org.flowengine.crm.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.LeadCmd;
import org.flowengine.crm.application.cmd.LeadTransferCmd;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.entity.FeCrmLead;
import org.flowengine.crm.domain.query.LeadQuery;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.flowengine.crm.domain.repository.FeCrmLeadRepository;
import org.flowengine.domain.model.common.PageResult;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 线索纯规则的行为锁定测试（重构前先写先绿）。
 *
 * <p>锁定对象是 LeadApplicationService 里不依赖仓储/登录态的规则
 * 在公共入口上的<b>当前</b>表现：枚举白名单的校验顺序与文案、创建缺省与公海判定、
 * 转客户守卫与客户缺省、领取守卫、领取/转移的归属变更口径。
 * 规则搬进 FeCrmLead 后本文件一行不改，仍须全绿。
 *
 * <p>线索仓储用内存替身（同名/手机号/邮箱计数、排除自身按端口注释口径实现），
 * 客户仓储与流水服务用 Mockito 桩；登录态用 LoginHelper 静态桩。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class LeadPureRuleBehaviorLockTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long LEAD_ID = 100L;
    private static final Long NEW_CUSTOMER_ID = 500L;

    private final InMemoryLeadRepository leadRepository = new InMemoryLeadRepository();

    @Mock
    private FeCrmCustomerRepository customerRepository;

    @Mock
    private CrmBizChangeLogApplicationService bizChangeLogApplicationService;

    private LeadApplicationService service() {
        return new LeadApplicationService(leadRepository, customerRepository, bizChangeLogApplicationService);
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
                default:
                    return null;
            }
        })) {
            action.run();
        }
    }

    /** 内存替身：按端口注释实现计数（排除自身）、逻辑删除与批量查保持入参顺序 */
    private static final class InMemoryLeadRepository implements FeCrmLeadRepository {
        private final Map<Long, FeCrmLead> store = new LinkedHashMap<>();
        private long seq = 9000L;

        @Override
        public FeCrmLead selectById(Long id) {
            return store.get(id);
        }

        @Override
        public List<FeCrmLead> selectByIds(List<Long> ids) {
            List<FeCrmLead> result = new ArrayList<>();
            for (Long id : ids) {
                FeCrmLead row = store.get(id);
                if (row != null) {
                    result.add(row);
                }
            }
            return result;
        }

        @Override
        public PageResult<FeCrmLead> selectPage(int pageNum, int pageSize, LeadQuery query) {
            throw new UnsupportedOperationException("分页不在本组用例路径上");
        }

        @Override
        public List<FeCrmLead> selectList(LeadQuery query) {
            return new ArrayList<>(store.values());
        }

        @Override
        public Long insert(FeCrmLead entity) {
            if (entity.getId() == null) {
                entity.setId(++seq);
            }
            store.put(entity.getId(), entity);
            return entity.getId();
        }

        @Override
        public int update(FeCrmLead entity) {
            store.put(entity.getId(), entity);
            return 1;
        }

        @Override
        public int updateBatch(List<FeCrmLead> entities) {
            entities.forEach(this::update);
            return entities.size();
        }

        @Override
        public int deleteById(Long id) {
            return store.remove(id) == null ? 0 : 1;
        }

        @Override
        public long countByLeadName(String leadName, Long excludeId) {
            return store.values().stream()
                    .filter(l -> Objects.equals(l.getLeadName(), leadName))
                    .filter(l -> excludeId == null || !excludeId.equals(l.getId()))
                    .count();
        }

        @Override
        public FeCrmLead selectByLeadName(String leadName) {
            return store.values().stream()
                    .filter(l -> Objects.equals(l.getLeadName(), leadName))
                    .findFirst().orElse(null);
        }

        @Override
        public long countByContactPhone(String contactPhone, Long excludeId) {
            return store.values().stream()
                    .filter(l -> Objects.equals(l.getContactPhone(), contactPhone))
                    .filter(l -> excludeId == null || !excludeId.equals(l.getId()))
                    .count();
        }

        @Override
        public FeCrmLead selectByContactPhone(String contactPhone) {
            return store.values().stream()
                    .filter(l -> Objects.equals(l.getContactPhone(), contactPhone))
                    .findFirst().orElse(null);
        }

        @Override
        public long countByContactEmail(String contactEmail, Long excludeId) {
            return store.values().stream()
                    .filter(l -> Objects.equals(l.getContactEmail(), contactEmail))
                    .filter(l -> excludeId == null || !excludeId.equals(l.getId()))
                    .count();
        }

        @Override
        public int updateTopFlag(List<Long> ids, String flag) {
            ids.forEach(id -> {
                FeCrmLead row = store.get(id);
                if (row != null) {
                    row.setIsTop(flag);
                }
            });
            return ids.size();
        }
    }

    /** 库里一条正常的「我的线索」：新线索、非公海、三星 */
    private FeCrmLead seed() {
        FeCrmLead lead = new FeCrmLead()
                .setId(LEAD_ID)
                .setLeadNo("XS1")
                .setLeadName("测试线索")
                .setCustomerName("测试客户")
                .setSource("phone")
                .setStatus("new")
                .setLevel(3)
                .setContactName("王联系")
                .setContactPhone("13800000000")
                .setContactEmail("lead@test.com")
                .setIndustry("制造")
                .setCity("上海")
                .setOwnerId(ME)
                .setOwnerName("张三")
                .setDeptId(MY_DEPT)
                .setIsPublic("0")
                .setFollowupCount(0)
                .setRemark("线索备注")
                .setDelFlag("0");
        leadRepository.insert(lead);
        return lead;
    }

    private LeadCmd createCmd(String name) {
        LeadCmd cmd = new LeadCmd();
        cmd.setLeadName(name);
        return cmd;
    }

    private LeadCmd updateCmd(String name) {
        LeadCmd cmd = createCmd(name);
        cmd.setId(LEAD_ID);
        return cmd;
    }

    private static String messageOf(Runnable action) {
        return assertThrows(ServiceException.class, action::run).getMessage();
    }

    // ---------- 创建：入口校验与唯一性 ----------

    @Test
    void 创建_空命令_报线索信息不能为空() {
        assertEquals("线索信息不能为空", messageOf(() -> service().create(null)));
    }

    @Test
    void 创建_空白名称_报线索名称不能为空() {
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("线索名称不能为空", messageOf(() -> service().create(createCmd("   ")))));
    }

    @Test
    void 创建_同名线索_报名称已存在() {
        seed();
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("线索名称「测试线索」已存在，请换一个",
                        messageOf(() -> service().create(createCmd("测试线索")))));
    }

    @Test
    void 创建_同手机号_报手机号已存在() {
        seed();
        LeadCmd cmd = createCmd("另一条线索");
        cmd.setContactPhone("13800000000");
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("联系人手机号「13800000000」已存在，请换一个",
                        messageOf(() -> service().create(cmd))));
    }

    @Test
    void 创建_同邮箱_报邮箱已存在() {
        seed();
        LeadCmd cmd = createCmd("另一条线索");
        cmd.setContactEmail("lead@test.com");
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("联系人邮箱「lead@test.com」已存在，请换一个",
                        messageOf(() -> service().create(cmd))));
    }

    // ---------- 创建：缺省与公海判定 ----------

    @Test
    void 创建_未传可选字段_落既定缺省() {
        asLogin(false, ME, MY_DEPT, () -> {
            Long id = service().create(createCmd("缺省线索"));
            FeCrmLead saved = leadRepository.selectById(id);
            assertEquals("new", saved.getStatus());
            assertEquals(3, saved.getLevel());
            assertTrue(saved.getLeadNo().startsWith("XS"));
            // 未指定归属人即入公共线索，归属人兜底到当前登录人
            assertEquals("1", saved.getIsPublic());
            assertEquals(ME, saved.getOwnerId());
            assertEquals("张三", saved.getOwnerName());
            assertEquals(MY_DEPT, saved.getDeptId());
            assertEquals(0, saved.getFollowupCount());
            assertNull(saved.getConvertedCustomerId());
            assertNull(saved.getConvertTime());
            assertNull(saved.getLastFollowupTime());
            assertEquals("0", saved.getDelFlag());
        });
    }

    @Test
    void 创建_指定归属人未传公海标记_默认私有() {
        LeadCmd cmd = createCmd("私有线索");
        cmd.setOwnerId(8002L);
        asLogin(false, ME, MY_DEPT, () -> {
            Long id = service().create(cmd);
            FeCrmLead saved = leadRepository.selectById(id);
            assertEquals("0", saved.getIsPublic());
            assertEquals(8002L, saved.getOwnerId());
        });
    }

    @Test
    void 创建_指定归属人且显式公海_以入参为准() {
        LeadCmd cmd = createCmd("显式公海线索");
        cmd.setOwnerId(8002L);
        cmd.setIsPublic(true);
        asLogin(false, ME, MY_DEPT, () -> {
            Long id = service().create(cmd);
            assertEquals("1", leadRepository.selectById(id).getIsPublic());
        });
    }

    @Test
    void 创建_未指定归属人即使传私有_仍入公海() {
        LeadCmd cmd = createCmd("无归属线索");
        cmd.setIsPublic(false);
        asLogin(false, ME, MY_DEPT, () -> {
            Long id = service().create(cmd);
            assertEquals("1", leadRepository.selectById(id).getIsPublic());
        });
    }

    @Test
    void 创建_无登录态且未指定归属_报归属人不能为空() {
        asLogin(false, null, null, () ->
                assertEquals("线索归属人不能为空", messageOf(() -> service().create(createCmd("无主线索")))));
    }

    @Test
    void 创建_显式传编号状态星级_以入参为准() {
        LeadCmd cmd = createCmd("显式线索");
        cmd.setLeadNo("XS-CUSTOM");
        cmd.setStatus("following");
        cmd.setLevel(5);
        asLogin(false, ME, MY_DEPT, () -> {
            Long id = service().create(cmd);
            FeCrmLead saved = leadRepository.selectById(id);
            assertEquals("XS-CUSTOM", saved.getLeadNo());
            assertEquals("following", saved.getStatus());
            assertEquals(5, saved.getLevel());
        });
    }

    // ---------- 创建：枚举白名单的顺序与文案 ----------

    @Test
    void 创建_非法状态_文案逐字() {
        LeadCmd cmd = createCmd("非法状态");
        cmd.setStatus("bogus");
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("线索状态取值不合法", messageOf(() -> service().create(cmd))));
    }

    @Test
    void 创建_状态与星级同时非法_先报状态() {
        LeadCmd cmd = createCmd("非法枚举");
        cmd.setStatus("bogus");
        cmd.setLevel(9);
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("线索状态取值不合法", messageOf(() -> service().create(cmd))));
    }

    @Test
    void 创建_星级越界_报星级范围() {
        LeadCmd cmd0 = createCmd("越界星级");
        cmd0.setLevel(0);
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("线索星级只能是 1~5", messageOf(() -> service().create(cmd0))));
        LeadCmd cmd6 = createCmd("越界星级");
        cmd6.setLevel(6);
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("线索星级只能是 1~5", messageOf(() -> service().create(cmd6))));
    }

    // ---------- 编辑：入口顺序与沿用原值 ----------

    @Test
    void 编辑_空id_报线索id不能为空() {
        assertEquals("线索 id 不能为空", messageOf(() -> service().update(null)));
        assertEquals("线索 id 不能为空", messageOf(() -> service().update(createCmd("无 id"))));
    }

    @Test
    void 编辑_不存在_报线索不存在或已删除() {
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("线索不存在或已删除", messageOf(() -> service().update(updateCmd("改名")))));
    }

    @Test
    void 编辑_不存在且空白名称_先报不存在() {
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("线索不存在或已删除", messageOf(() -> service().update(updateCmd("   ")))));
    }

    @Test
    void 编辑_空白名称_报线索名称不能为空() {
        seed();
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("线索名称不能为空", messageOf(() -> service().update(updateCmd("   ")))));
    }

    @Test
    void 编辑_未传状态星级编号_沿用原值() {
        FeCrmLead seeded = seed();
        seeded.setStatus("following");
        seeded.setLevel(4);
        asLogin(false, ME, MY_DEPT, () -> service().update(updateCmd("改名")));
        FeCrmLead saved = leadRepository.selectById(LEAD_ID);
        assertEquals("following", saved.getStatus());
        assertEquals(4, saved.getLevel());
        assertEquals("XS1", saved.getLeadNo());
        assertEquals("改名", saved.getLeadName());
    }

    @Test
    void 编辑_非法状态_文案逐字() {
        seed();
        LeadCmd cmd = updateCmd("测试线索");
        cmd.setStatus("bogus");
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("线索状态取值不合法", messageOf(() -> service().update(cmd))));
    }

    @Test
    void 编辑_非法星级_文案逐字() {
        seed();
        LeadCmd cmd = updateCmd("测试线索");
        cmd.setLevel(9);
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("线索星级只能是 1~5", messageOf(() -> service().update(cmd))));
    }

    @Test
    void 编辑_改名称撞其它线索_报名称已存在() {
        seed();
        leadRepository.insert(new FeCrmLead().setId(200L).setLeadName("占用名").setOwnerId(ME));
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("线索名称「占用名」已存在，请换一个",
                        messageOf(() -> service().update(updateCmd("占用名")))));
    }

    // ---------- 转客户：守卫与客户缺省 ----------

    @Test
    void 转客户_已转换_报不能重复转换() {
        FeCrmLead seeded = seed();
        seeded.setStatus("converted");
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("该线索已转客户，不能重复转换", messageOf(() -> service().convert(LEAD_ID))));
    }

    @Test
    void 转客户_线索无归属人_报无法转客户() {
        FeCrmLead seeded = seed();
        seeded.setOwnerId(null);
        seeded.setIsPublic("1");
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("线索归属人为空，无法转客户", messageOf(() -> service().convert(LEAD_ID))));
    }

    @Test
    void 转客户_成功_客户落既定缺省且线索回填转换痕迹() {
        seed();
        when(customerRepository.insert(any(FeCrmCustomer.class))).thenAnswer(invocation -> {
            FeCrmCustomer customer = invocation.getArgument(0);
            customer.setId(NEW_CUSTOMER_ID);
            return NEW_CUSTOMER_ID;
        });
        asLogin(false, ME, MY_DEPT, () -> {
            Long customerId = service().convert(LEAD_ID);
            assertEquals(NEW_CUSTOMER_ID, customerId);
        });
        ArgumentCaptor<FeCrmCustomer> captor = ArgumentCaptor.forClass(FeCrmCustomer.class);
        org.mockito.Mockito.verify(customerRepository).insert(captor.capture());
        FeCrmCustomer customer = captor.getValue();
        assertTrue(customer.getCustomerNo().startsWith("KH"));
        assertEquals("测试客户", customer.getCustomerName());
        assertEquals("enterprise", customer.getCustomerType());
        assertEquals("phone", customer.getSource());
        assertEquals(3, customer.getLevel());
        assertEquals("potential", customer.getStatus());
        assertEquals("制造", customer.getIndustry());
        assertEquals("上海", customer.getCity());
        assertEquals(ME, customer.getOwnerId());
        assertEquals("张三", customer.getOwnerName());
        assertEquals(MY_DEPT, customer.getDeptId());
        assertEquals("[]", customer.getTeam());
        assertEquals("0", customer.getIsPublic());
        assertEquals("0", customer.getIsKey());
        assertEquals("0", customer.getProtectFlag());
        assertEquals(0, customer.getFollowupCount());
        assertEquals(0, customer.getDealCount());
        assertEquals(BigDecimal.ZERO, customer.getTotalAmount());
        assertEquals("线索备注", customer.getRemark());
        assertEquals("0", customer.getDelFlag());
        FeCrmLead lead = leadRepository.selectById(LEAD_ID);
        assertEquals("converted", lead.getStatus());
        assertEquals(NEW_CUSTOMER_ID, lead.getConvertedCustomerId());
        assertNotNull(lead.getConvertTime());
    }

    @Test
    void 转客户_客户名为空_回落线索名() {
        FeCrmLead seeded = seed();
        seeded.setCustomerName("   ");
        when(customerRepository.insert(any(FeCrmCustomer.class))).thenReturn(NEW_CUSTOMER_ID);
        asLogin(false, ME, MY_DEPT, () -> service().convert(LEAD_ID));
        ArgumentCaptor<FeCrmCustomer> captor = ArgumentCaptor.forClass(FeCrmCustomer.class);
        org.mockito.Mockito.verify(customerRepository).insert(captor.capture());
        assertEquals("测试线索", captor.getValue().getCustomerName());
    }

    @Test
    void 转客户_星级为空_默认三星() {
        FeCrmLead seeded = seed();
        seeded.setLevel(null);
        when(customerRepository.insert(any(FeCrmCustomer.class))).thenReturn(NEW_CUSTOMER_ID);
        asLogin(false, ME, MY_DEPT, () -> service().convert(LEAD_ID));
        ArgumentCaptor<FeCrmCustomer> captor = ArgumentCaptor.forClass(FeCrmCustomer.class);
        org.mockito.Mockito.verify(customerRepository).insert(captor.capture());
        assertEquals(3, captor.getValue().getLevel());
    }

    // ---------- 领取：守卫与归属 ----------

    @Test
    void 领取_非公共线索_报无法领取() {
        seed();
        asLogin(false, ME, MY_DEPT, () ->
                assertEquals("该线索不是公共线索，无法领取", messageOf(() -> service().claim(LEAD_ID))));
    }

    @Test
    void 领取_无登录态_报未获取到当前登录用户() {
        FeCrmLead seeded = seed();
        seeded.setIsPublic("1");
        asLogin(false, null, null, () ->
                assertEquals("未获取到当前登录用户，无法领取线索", messageOf(() -> service().claim(LEAD_ID))));
    }

    @Test
    void 领取_成功_归我且移出公海() {
        FeCrmLead seeded = seed();
        seeded.setIsPublic("1");
        seeded.setOwnerId(8002L);
        seeded.setOwnerName("李四");
        asLogin(false, ME, MY_DEPT, () -> service().claim(LEAD_ID));
        FeCrmLead saved = leadRepository.selectById(LEAD_ID);
        assertEquals(ME, saved.getOwnerId());
        assertEquals("张三", saved.getOwnerName());
        assertEquals(MY_DEPT, saved.getDeptId());
        assertEquals("0", saved.getIsPublic());
    }

    // ---------- 转移：归属变更口径 ----------

    @Test
    void 转移_空命令或空归属人_报新的归属人不能为空() {
        assertEquals("新的归属人不能为空", messageOf(() -> service().transfer(LEAD_ID, null)));
        assertEquals("新的归属人不能为空",
                messageOf(() -> service().transfer(LEAD_ID, new LeadTransferCmd())));
    }

    @Test
    void 转移_成功_归属变更且移出公海() {
        FeCrmLead seeded = seed();
        seeded.setIsPublic("1");
        LeadTransferCmd cmd = new LeadTransferCmd();
        cmd.setOwnerId(8002L);
        cmd.setOwnerName("李四");
        cmd.setDeptId(3002L);
        cmd.setReason("客户交接");
        asLogin(false, ME, MY_DEPT, () -> service().transfer(LEAD_ID, cmd));
        FeCrmLead saved = leadRepository.selectById(LEAD_ID);
        assertEquals(8002L, saved.getOwnerId());
        assertEquals("李四", saved.getOwnerName());
        assertEquals(3002L, saved.getDeptId());
        assertEquals("0", saved.getIsPublic());
    }

    @Test
    void 转移_未传名称部门_置空而不是沿用() {
        seed();
        LeadTransferCmd cmd = new LeadTransferCmd();
        cmd.setOwnerId(8002L);
        asLogin(false, ME, MY_DEPT, () -> service().transfer(LEAD_ID, cmd));
        FeCrmLead saved = leadRepository.selectById(LEAD_ID);
        assertEquals(8002L, saved.getOwnerId());
        assertNull(saved.getOwnerName());
        assertNull(saved.getDeptId());
    }
}
package org.flowengine.crm.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.ContactCmd;
import org.flowengine.crm.domain.entity.FeCrmContact;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.query.ContactQuery;
import org.flowengine.crm.domain.repository.FeCrmContactRepository;
import org.flowengine.crm.domain.repository.FeCrmCustomerRepository;
import org.flowengine.domain.model.common.PageResult;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 联系人纯规则的行为锁定测试（重构前先写先绿）。
 *
 * <p>锁定对象是 ContactApplicationService 里不依赖仓储/登录态的规则
 * 在公共入口上的<b>当前</b>表现：关键联系人标志白名单文案、创建缺省、
 * 冗余客户名以客户主数据为准（创建与编辑同一口径）。
 * 规则搬进 FeCrmContact 后本文件一行不改，仍须全绿。
 *
 * <p>联系人仓储用内存替身（手机号/邮箱/微信号计数、排除自身按端口注释口径实现），
 * 客户仓储与流水服务用 Mockito 桩；登录态用 LoginHelper 静态桩。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ContactPureRuleBehaviorLockTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long CONTACT_ID = 100L;
    private static final Long CUSTOMER_ID = 10L;

    private final InMemoryContactRepository contactRepository = new InMemoryContactRepository();

    @Mock
    private FeCrmCustomerRepository customerRepository;

    @Mock
    private CrmBizChangeLogApplicationService bizChangeLogApplicationService;

    private ContactApplicationService service() {
        return new ContactApplicationService(contactRepository, customerRepository, bizChangeLogApplicationService);
    }

    private static void asLogin(Long userId, Long deptId, Runnable action) {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, invocation -> {
            String method = invocation.getMethod().getName();
            switch (method) {
                case "isSuperAdmin":
                    return false;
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
    private static final class InMemoryContactRepository implements FeCrmContactRepository {
        private final Map<Long, FeCrmContact> store = new LinkedHashMap<>();
        private long seq = 9000L;

        @Override
        public FeCrmContact selectById(Long id) {
            return store.get(id);
        }

        @Override
        public List<FeCrmContact> selectByIds(List<Long> ids) {
            List<FeCrmContact> result = new ArrayList<>();
            for (Long id : ids) {
                FeCrmContact row = store.get(id);
                if (row != null) {
                    result.add(row);
                }
            }
            return result;
        }

        @Override
        public PageResult<FeCrmContact> selectPage(int pageNum, int pageSize, ContactQuery query) {
            throw new UnsupportedOperationException("分页不在本组用例路径上");
        }

        @Override
        public List<FeCrmContact> selectList(ContactQuery query) {
            return new ArrayList<>(store.values());
        }

        @Override
        public List<FeCrmContact> selectByCustomerId(Long customerId) {
            List<FeCrmContact> result = new ArrayList<>();
            for (FeCrmContact row : store.values()) {
                if (Objects.equals(row.getCustomerId(), customerId)) {
                    result.add(row);
                }
            }
            return result;
        }

        @Override
        public Long insert(FeCrmContact entity) {
            if (entity.getId() == null) {
                entity.setId(++seq);
            }
            store.put(entity.getId(), entity);
            return entity.getId();
        }

        @Override
        public int update(FeCrmContact entity) {
            store.put(entity.getId(), entity);
            return 1;
        }

        @Override
        public int updateBatch(List<FeCrmContact> entities) {
            entities.forEach(this::update);
            return entities.size();
        }

        @Override
        public int deleteById(Long id) {
            return store.remove(id) == null ? 0 : 1;
        }

        @Override
        public long countByPhone(String phone, Long excludeId) {
            return store.values().stream()
                    .filter(c -> Objects.equals(c.getPhone(), phone))
                    .filter(c -> excludeId == null || !excludeId.equals(c.getId()))
                    .count();
        }

        @Override
        public FeCrmContact selectByPhone(String phone) {
            return store.values().stream()
                    .filter(c -> Objects.equals(c.getPhone(), phone))
                    .findFirst().orElse(null);
        }

        @Override
        public long countByEmail(String email, Long excludeId) {
            return store.values().stream()
                    .filter(c -> Objects.equals(c.getEmail(), email))
                    .filter(c -> excludeId == null || !excludeId.equals(c.getId()))
                    .count();
        }

        @Override
        public long countByWechat(String wechat, Long excludeId) {
            return store.values().stream()
                    .filter(c -> Objects.equals(c.getWechat(), wechat))
                    .filter(c -> excludeId == null || !excludeId.equals(c.getId()))
                    .count();
        }
    }

    /** 库里一条正常的「我的联系人」：非关键、已挂客户 */
    private FeCrmContact seed() {
        FeCrmContact contact = new FeCrmContact()
                .setId(CONTACT_ID)
                .setContactNo("LXR1")
                .setContactName("测试联系人")
                .setPhone("13800000000")
                .setEmail("contact@test.com")
                .setWechat("wx-test")
                .setCustomerId(CUSTOMER_ID)
                .setCustomerName("测试客户")
                .setIsKey("0")
                .setOwnerId(ME)
                .setOwnerName("张三")
                .setDeptId(MY_DEPT)
                .setDelFlag("0");
        contactRepository.insert(contact);
        return contact;
    }

    private ContactCmd createCmd(String name) {
        ContactCmd cmd = new ContactCmd();
        cmd.setContactName(name);
        return cmd;
    }

    private ContactCmd updateCmd(String name) {
        ContactCmd cmd = createCmd(name);
        cmd.setId(CONTACT_ID);
        return cmd;
    }

    private static String messageOf(Runnable action) {
        return assertThrows(ServiceException.class, action::run).getMessage();
    }

    // ---------- 创建：入口校验与唯一性 ----------

    @Test
    void 创建_空命令_报联系人信息不能为空() {
        assertEquals("联系人信息不能为空", messageOf(() -> service().create(null)));
    }

    @Test
    void 创建_空白姓名_报联系人姓名不能为空() {
        asLogin(ME, MY_DEPT, () ->
                assertEquals("联系人姓名不能为空", messageOf(() -> service().create(createCmd("   ")))));
    }

    @Test
    void 创建_同手机号_报手机号已存在() {
        seed();
        ContactCmd cmd = createCmd("另一联系人");
        cmd.setPhone("13800000000");
        asLogin(ME, MY_DEPT, () ->
                assertEquals("手机号「13800000000」已存在，请换一个", messageOf(() -> service().create(cmd))));
    }

    @Test
    void 创建_同邮箱_报邮箱已存在() {
        seed();
        ContactCmd cmd = createCmd("另一联系人");
        cmd.setEmail("contact@test.com");
        asLogin(ME, MY_DEPT, () ->
                assertEquals("邮箱「contact@test.com」已存在，请换一个", messageOf(() -> service().create(cmd))));
    }

    @Test
    void 创建_同微信号_报微信号已存在() {
        seed();
        ContactCmd cmd = createCmd("另一联系人");
        cmd.setWechat("wx-test");
        asLogin(ME, MY_DEPT, () ->
                assertEquals("微信号「wx-test」已存在，请换一个", messageOf(() -> service().create(cmd))));
    }

    // ---------- 创建：缺省与冗余客户名 ----------

    @Test
    void 创建_未传可选字段_落既定缺省() {
        asLogin(ME, MY_DEPT, () -> {
            Long id = service().create(createCmd("缺省联系人"));
            FeCrmContact saved = contactRepository.selectById(id);
            assertEquals("0", saved.getIsKey());
            assertEquals("0", saved.getDelFlag());
            assertEquals(ME, saved.getOwnerId());
            assertEquals("张三", saved.getOwnerName());
            assertEquals(MY_DEPT, saved.getDeptId());
        });
    }

    @Test
    void 创建_关键联系人传true_落1() {
        ContactCmd cmd = createCmd("关键联系人");
        cmd.setIsKey(true);
        asLogin(ME, MY_DEPT, () -> {
            Long id = service().create(cmd);
            assertEquals("1", contactRepository.selectById(id).getIsKey());
        });
    }

    @Test
    void 创建_客户不存在_报所属客户不存在或已删除() {
        ContactCmd cmd = createCmd("挂空客户");
        cmd.setCustomerId(999L);
        when(customerRepository.selectById(999L)).thenReturn(null);
        asLogin(ME, MY_DEPT, () ->
                assertEquals("所属客户不存在或已删除", messageOf(() -> service().create(cmd))));
    }

    @Test
    void 创建_客户名以客户主数据为准() {
        ContactCmd cmd = createCmd("冗余客户名");
        cmd.setCustomerId(CUSTOMER_ID);
        cmd.setCustomerName("旧名");
        when(customerRepository.selectById(CUSTOMER_ID))
                .thenReturn(new FeCrmCustomer().setId(CUSTOMER_ID).setCustomerName("新名"));
        asLogin(ME, MY_DEPT, () -> {
            Long id = service().create(cmd);
            assertEquals("新名", contactRepository.selectById(id).getCustomerName());
        });
    }

    @Test
    void 创建_未指定客户_保留入参客户名() {
        ContactCmd cmd = createCmd("未挂客户");
        cmd.setCustomerName("入参客户名");
        asLogin(ME, MY_DEPT, () -> {
            Long id = service().create(cmd);
            assertEquals("入参客户名", contactRepository.selectById(id).getCustomerName());
        });
    }

    @Test
    void 创建_无登录态且未指定归属_归属落null不拦截() {
        asLogin(null, null, () -> {
            Long id = service().create(createCmd("无主联系人"));
            FeCrmContact saved = contactRepository.selectById(id);
            assertNull(saved.getOwnerId());
            assertNull(saved.getOwnerName());
            assertNull(saved.getDeptId());
        });
    }

    // ---------- 编辑：入口顺序与标志补丁 ----------

    @Test
    void 编辑_空id_报联系人id不能为空() {
        assertEquals("联系人 id 不能为空", messageOf(() -> service().update(null)));
        assertEquals("联系人 id 不能为空", messageOf(() -> service().update(createCmd("无 id"))));
    }

    @Test
    void 编辑_不存在_报联系人不存在或已删除() {
        asLogin(ME, MY_DEPT, () ->
                assertEquals("联系人不存在或已删除", messageOf(() -> service().update(updateCmd("改名")))));
    }

    @Test
    void 编辑_空白姓名_报联系人姓名不能为空() {
        seed();
        asLogin(ME, MY_DEPT, () ->
                assertEquals("联系人姓名不能为空", messageOf(() -> service().update(updateCmd("   ")))));
    }

    @Test
    void 编辑_未传关键标记_沿用原值() {
        FeCrmContact seeded = seed();
        seeded.setIsKey("1");
        asLogin(ME, MY_DEPT, () -> service().update(updateCmd("改名")));
        assertEquals("1", contactRepository.selectById(CONTACT_ID).getIsKey());
    }

    @Test
    void 编辑_关键标记传false_落0() {
        FeCrmContact seeded = seed();
        seeded.setIsKey("1");
        ContactCmd cmd = updateCmd("测试联系人");
        cmd.setIsKey(false);
        asLogin(ME, MY_DEPT, () -> service().update(cmd));
        assertEquals("0", contactRepository.selectById(CONTACT_ID).getIsKey());
    }

    @Test
    void 编辑_存量脏标记且未传新值_报关键联系人标记只能是0或1() {
        FeCrmContact seeded = seed();
        seeded.setIsKey("x");
        asLogin(ME, MY_DEPT, () ->
                assertEquals("关键联系人标记只能是 0 或 1",
                        messageOf(() -> service().update(updateCmd("测试联系人")))));
    }

    @Test
    void 编辑_客户名以客户主数据为准() {
        seed();
        ContactCmd cmd = updateCmd("测试联系人");
        cmd.setCustomerId(CUSTOMER_ID);
        cmd.setCustomerName("旧名");
        when(customerRepository.selectById(CUSTOMER_ID))
                .thenReturn(new FeCrmCustomer().setId(CUSTOMER_ID).setCustomerName("新名"));
        asLogin(ME, MY_DEPT, () -> service().update(cmd));
        assertEquals("新名", contactRepository.selectById(CONTACT_ID).getCustomerName());
    }

    @Test
    void 编辑_换绑客户_冗余名随新客户() {
        seed();
        ContactCmd cmd = updateCmd("测试联系人");
        cmd.setCustomerId(20L);
        when(customerRepository.selectById(20L))
                .thenReturn(new FeCrmCustomer().setId(20L).setCustomerName("另一客户"));
        asLogin(ME, MY_DEPT, () -> service().update(cmd));
        FeCrmContact saved = contactRepository.selectById(CONTACT_ID);
        assertEquals(20L, saved.getCustomerId());
        assertEquals("另一客户", saved.getCustomerName());
    }

    // ---------- 删除 ----------

    @Test
    void 删除_不存在_报联系人不存在或已删除() {
        assertEquals("联系人不存在或已删除", messageOf(() -> service().remove(CONTACT_ID)));
    }

    @Test
    void 删除_存在_放行() {
        seed();
        service().remove(CONTACT_ID);
        assertNull(contactRepository.selectById(CONTACT_ID));
    }
}
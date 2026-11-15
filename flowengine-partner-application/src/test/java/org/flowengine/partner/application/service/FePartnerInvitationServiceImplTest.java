package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerInvitationCmd;
import org.flowengine.partner.application.service.impl.FePartnerInvitationServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerInvitation;
import org.flowengine.partner.domain.query.FePartnerInvitationQuery;
import org.flowengine.partner.domain.repository.FePartnerInvitationRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 20261115-chenweihua：伙伴邀请应用服务契约口径测试（契约 01 卷资源 invitation，owner 档）。
 * 钉住：token/inviteNo 服务端生成、有效期缺省 7 天（显式入参尊重）、联系方式格式校验、
 * 同联系人 pending 未过期查重（过期不阻断）、DELETE 语义是取消（仅 pending、置 cancelled 记录保留）、
 * inviter_id 收敛（超管 all 不收敛，其余本人）、单条 403、version 纪律、固定文案逐字。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerInvitationServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "邀请不存在或已删除";
    private static final String SCOPE_MSG = "没有权限操作该邀请";
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final FakeInvitationRepository repo = new FakeInvitationRepository();
    private final FePartnerInvitationServiceImpl service = new FePartnerInvitationServiceImpl(repo);

    @Test
    void 发送_默认值_token与inviteNo生成_有效期7天_inviter服务端置() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(baseCmd());
            FePartnerInvitation saved = repo.selectById(id);
            assertNotNull(saved);
            assertEquals(1, saved.getVersion());
            assertEquals("pending", saved.getStatus());
            assertTrue(saved.getInviteNo().startsWith("INV"), "inviteNo 服务端生成 INV 前缀");
            assertNotNull(saved.getToken());
            assertTrue(saved.getToken().length() >= 16, "token 服务端生成");
            assertEquals(ME, saved.getInviterId(), "inviterId 取登录态（内部列）");
            assertEquals("测试员", saved.getInviterName(), "inviterName 取登录昵称，不接受客户端入参");
            assertEquals(LocalDate.now().plusDays(7).format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
                    saved.getExpireTime().substring(0, 10), "缺省有效期 7 天");
            assertEquals("0", saved.getDelFlag());
        }
    }

    @Test
    void 发送_显式有效期尊重入参_兼容日期口径() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerInvitationCmd cmd = baseCmd();
            cmd.setExpireTime("2026-12-31");
            Long id = service.create(cmd);
            assertEquals("2026-12-31 00:00:00", repo.selectById(id).getExpireTime(),
                    "前端表单只给 yyyy-MM-dd，补零点落库");
        }
    }

    @Test
    void 发送_联系方式格式校验_报中文() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerInvitationCmd badPhone = baseCmd();
            badPhone.setInviteePhone("12345");
            assertEquals("联系方式格式不正确",
                    assertThrows(ServiceException.class, () -> service.create(badPhone)).getMessage());

            PartnerInvitationCmd badEmail = baseCmd();
            badEmail.setInviteeContact("not-an-email@");
            badEmail.setInviteePhone(null);
            assertEquals("联系方式格式不正确",
                    assertThrows(ServiceException.class, () -> service.create(badEmail)).getMessage());

            PartnerInvitationCmd bothBlank = baseCmd();
            bothBlank.setInviteeContact("  ");
            bothBlank.setInviteePhone(null);
            assertEquals("联系方式格式不正确",
                    assertThrows(ServiceException.class, () -> service.create(bothBlank)).getMessage());
        }
    }

    @Test
    void 发送_名称与角色必填_报中文() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerInvitationCmd noName = baseCmd();
            noName.setPartnerName(" ");
            assertEquals("伙伴名称不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noName)).getMessage());

            PartnerInvitationCmd noRole = baseCmd();
            noRole.setRoleType(null);
            assertEquals("邀请角色不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noRole)).getMessage());

            PartnerInvitationCmd badRole = baseCmd();
            badRole.setRoleType("vip");
            assertEquals("邀请角色取值非法：vip",
                    assertThrows(ServiceException.class, () -> service.create(badRole)).getMessage());
        }
    }

    @Test
    void 发送_同联系人pending未过期_查重报中文() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(baseCmd());
            PartnerInvitationCmd again = baseCmd();
            again.setPartnerName("另一家意向伙伴");
            assertEquals("该联系人已有待接受的邀请，请勿重复发送",
                    assertThrows(ServiceException.class, () -> service.create(again)).getMessage());
        }
    }

    @Test
    void 发送_同联系人pending已过期_不阻断重发() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            FePartnerInvitation expired = new FePartnerInvitation();
            expired.setInviteNo("INV-OLD");
            expired.setPartnerName("旧意向");
            expired.setRoleType("supplier");
            expired.setInviteeContact("何工");
            expired.setInviteePhone("13800001111");
            expired.setToken("old-token");
            expired.setExpireTime(LocalDateTime.now().minusDays(1).format(DATETIME));
            expired.setStatus("pending");
            expired.setInviterId(ME);
            expired.setVersion(1);
            expired.setDelFlag("0");
            repo.insert(expired);

            Long id = service.create(baseCmd());
            assertNotNull(repo.selectById(id), "过期 pending 不算重复，可重发");
        }
    }

    @Test
    void 取消_仅pending可取消_置cancelled记录保留() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(baseCmd());
            assertEquals("请选择要取消的邀请",
                    assertThrows(ServiceException.class, () -> service.cancel(List.of())).getMessage());

            service.cancel(List.of(id));
            FePartnerInvitation saved = repo.selectById(id);
            assertNotNull(saved, "取消不是删除，记录保留");
            assertEquals("cancelled", saved.getStatus());
            assertEquals("0", saved.getDelFlag(), "取消不做逻辑删");
        }
    }

    @Test
    void 取消_非pending拒绝_越权拒绝403() {
        Long acceptedId;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            FePartnerInvitation accepted = new FePartnerInvitation();
            accepted.setInviteNo("INV-ACCEPTED");
            accepted.setPartnerName("已接受伙伴");
            accepted.setRoleType("dealer");
            accepted.setInviteePhone("13800002222");
            accepted.setToken("accepted-token");
            accepted.setExpireTime(LocalDateTime.now().plusDays(3).format(DATETIME));
            accepted.setStatus("accepted");
            accepted.setInviterId(ME);
            accepted.setVersion(1);
            accepted.setDelFlag("0");
            acceptedId = repo.insert(accepted);
            assertEquals("只有待接受的邀请可以取消",
                    assertThrows(ServiceException.class, () -> service.cancel(List.of(acceptedId))).getMessage());
        }
        Long mine;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mine = service.create(baseCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.cancel(List.of(mine)));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
            assertEquals("pending", repo.selectById(mine).getStatus(), "越权取消不得生效");
        }
    }

    @Test
    void 修改_只改资料_不碰状态机与令牌_version纪律() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(baseCmd());
            FePartnerInvitation before = repo.selectById(id);

            PartnerInvitationCmd noVer = baseCmd();
            noVer.setId(id);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVer)).getMessage());

            PartnerInvitationCmd cmd = baseCmd();
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setPartnerName("改名后的意向伙伴");
            cmd.setInviteePhone("13900009999");
            service.update(cmd);
            FePartnerInvitation saved = repo.selectById(id);
            assertEquals("改名后的意向伙伴", saved.getPartnerName());
            assertEquals("13900009999", saved.getInviteePhone());
            assertEquals(2, saved.getVersion());
            assertEquals("pending", saved.getStatus(), "通用 PUT 不碰 status");
            assertEquals(before.getToken(), saved.getToken(), "token 不可改");
            assertEquals(before.getInviteNo(), saved.getInviteNo(), "inviteNo 不可改");
            assertEquals(before.getExpireTime(), saved.getExpireTime(), "expireTime 通用 PUT 不改");
        }
    }

    @Test
    void 列表_非超管收敛到本人_超管all不收敛() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.page(1, 10, null);
            assertEquals(ME, repo.lastScopeInviterId, "不传 scope 收敛到本人 inviter_id");
            service.page(1, 10, new FePartnerInvitationQuery().setScope("all"));
            assertEquals(ME, repo.lastScopeInviterId, "非超管 all 降级收敛到本人");
            service.page(1, 10, new FePartnerInvitationQuery().setScope("dept"));
            assertEquals(ME, repo.lastScopeInviterId, "邀请表无部门列，dept 等同 mine");
        }
        try (MockedStatic<LoginHelper> login = superAdmin()) {
            service.page(1, 10, new FePartnerInvitationQuery().setScope("all"));
            assertNull(repo.lastScopeInviterId, "超管 all 不收敛");
        }
    }

    @Test
    void 详情_他人邀请403_超管放行() {
        Long mine;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mine = service.create(baseCmd());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(mine));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.detail(424242L)).getMessage());
        }
        try (MockedStatic<LoginHelper> login = superAdmin()) {
            assertNotNull(service.detail(mine), "超管可看任意邀请");
        }
    }

    @Test
    void 列表_分页上限500_缺省10() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(baseCmd());
            PageResult<FePartnerInvitation> capped = service.page(1, 9999, null);
            assertEquals(500, capped.getPageSize(), "pageSize 上限 500");
            PageResult<FePartnerInvitation> defaultSize = service.page(1, 0, null);
            assertEquals(10, defaultSize.getPageSize(), "缺省 10");
            assertNotEquals(0, capped.getTotal());
        }
    }

    // ==================== 工具 ====================

    private static PartnerInvitationCmd baseCmd() {
        PartnerInvitationCmd cmd = new PartnerInvitationCmd();
        cmd.setPartnerName("待注册·精密铸造厂");
        cmd.setRoleType("supplier");
        cmd.setInviteeContact("何工");
        cmd.setInviteePhone("13800001111");
        return cmd;
    }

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

    private static MockedStatic<LoginHelper> superAdmin() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(true);
        login.when(LoginHelper::getUserId).thenReturn(1L);
        login.when(LoginHelper::getDeptId).thenReturn(100L);
        login.when(LoginHelper::getUsername).thenReturn("admin");
        login.when(LoginHelper::getNickName).thenReturn("超级管理员");
        login.when(LoginHelper::getDeptName).thenReturn("总部");
        return login;
    }

    /** 邀请仓储 fake：防御性拷贝 + 乐观锁；无 deleteByIds（取消走 update）；查重对齐 pending+未过期口径 */
    private static final class FakeInvitationRepository implements FePartnerInvitationRepository {

        private final Map<Long, FePartnerInvitation> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        Long lastScopeInviterId;

        @Override
        public FePartnerInvitation selectById(Long id) {
            FePartnerInvitation stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public FePartnerInvitation selectPendingByContact(String inviteeContact, String inviteePhone,
                                                          LocalDateTime now) {
            LocalDateTime baseline = now == null ? LocalDateTime.now() : now;
            for (FePartnerInvitation row : rows.values()) {
                if ("1".equals(row.getDelFlag()) || !"pending".equals(row.getStatus())) {
                    continue;
                }
                LocalDateTime expire = LocalDateTime.parse(row.getExpireTime(), DATETIME);
                if (!expire.isAfter(baseline)) {
                    continue;
                }
                boolean contactHit = inviteeContact != null && inviteeContact.equals(row.getInviteeContact());
                boolean phoneHit = inviteePhone != null && inviteePhone.equals(row.getInviteePhone());
                if (contactHit || phoneHit) {
                    return copy(row);
                }
            }
            return null;
        }

        @Override
        public PageResult<FePartnerInvitation> selectPage(int pageNum, int pageSize, FePartnerInvitationQuery query,
                                                          Long scopeInviterId) {
            this.lastScopeInviterId = scopeInviterId;
            List<FePartnerInvitation> alive = new ArrayList<>();
            for (FePartnerInvitation row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (scopeInviterId != null && !Objects.equals(row.getInviterId(), scopeInviterId)) {
                    continue;
                }
                alive.add(copy(row));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FePartnerInvitation entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerInvitation entity) {
            FePartnerInvitation stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerInvitation next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        private static FePartnerInvitation copy(FePartnerInvitation src) {
            FePartnerInvitation dst = new FePartnerInvitation();
            dst.setId(src.getId());
            dst.setInviteNo(src.getInviteNo());
            dst.setPartnerName(src.getPartnerName());
            dst.setRoleType(src.getRoleType());
            dst.setInviteeContact(src.getInviteeContact());
            dst.setInviteePhone(src.getInviteePhone());
            dst.setToken(src.getToken());
            dst.setExpireTime(src.getExpireTime());
            dst.setStatus(src.getStatus());
            dst.setInviterName(src.getInviterName());
            dst.setInviterId(src.getInviterId());
            dst.setVersion(src.getVersion());
            dst.setDelFlag(src.getDelFlag());
            dst.setTenantId(src.getTenantId());
            dst.setCreateBy(src.getCreateBy());
            dst.setCreateTime(src.getCreateTime());
            dst.setUpdateBy(src.getUpdateBy());
            dst.setUpdateTime(src.getUpdateTime());
            return dst;
        }
    }
}
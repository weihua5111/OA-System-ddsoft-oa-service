package org.flowengine.partner.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerIdentityRegisterCmd;
import org.flowengine.partner.application.cmd.PartnerIdentityRegisterDecideCmd;
import org.flowengine.partner.application.service.impl.FePartnerIdentityRegisterServiceImpl;
import org.flowengine.partner.application.support.PartnerJsonText;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIdentityRegister;
import org.flowengine.partner.domain.repository.FePartnerIdentityRegisterRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 门户注册申请应用服务契约口径测试（契约 05 卷 §5.6 / 附录 A.100.15，真源 demo/identity.ts）。
 * 20261116-chenweihua：钉住注册守卫序与缺省值（submitted/fixHistory=[]/submittedAt 今日/admissionId AD-雪花）、
 * 附件 JSON 落库、审批守卫序（驳回必填理由）、通过缺省结论与自定义审核人（缺省登录态）、驳回记录理由、
 * 乐观锁冲突、列表状态过滤与分页归一。
 *
 * @author chenweihua
 * @date 2026-11-16
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerIdentityRegisterServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private final FakeRegisterRepository registerRepo = new FakeRegisterRepository();
    private final FePartnerIdentityRegisterServiceImpl service =
            new FePartnerIdentityRegisterServiceImpl(registerRepo);

    // ==================== ① 注册 ====================

    @Test
    void 注册_守卫序与缺省值() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("注册信息不能为空",
                    assertThrows(ServiceException.class, () -> service.register(null)).getMessage());
            assertEquals("请填写企业或机构名称",
                    assertThrows(ServiceException.class,
                            () -> service.register(registerCmd("supplier", " ", null))).getMessage());
            assertEquals("请填写企业或机构名称",
                    assertThrows(ServiceException.class,
                            () -> service.register(registerCmd("supplier", null, null))).getMessage());

            FePartnerIdentityRegister r = service.register(registerCmd("supplier", " 华东电气有限公司 ", Arrays.asList("营业执照.pdf")));
            assertNotNull(r.getId());
            assertEquals("submitted", r.getStatus());
            assertEquals("华东电气有限公司", r.getPartySnapshot(), "partySnapshot trim");
            assertEquals("supplier", r.getRole());
            assertEquals("[]", r.getFixHistory(), "05 卷补正历史恒空");
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), r.getSubmittedAt());
            assertTrue(r.getAdmissionId().startsWith("AD-"), "admissionId 简化雪花单号");
            assertNull(r.getConclusion());
            assertNull(r.getRejectReason());
            assertNull(r.getDecidedAt());
            assertNull(r.getDecidedBy());
            assertEquals(1, r.getVersion());
            assertEquals(Arrays.asList("营业执照.pdf"), PartnerJsonText.readStringList(r.getAttachments()));
        }
    }

    @Test
    void 注册_附件JSON落库() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            FePartnerIdentityRegister r = service.register(registerCmd("dealer", "某渠道商", Arrays.asList("a.pdf", "b.pdf")));
            assertEquals(Arrays.asList("a.pdf", "b.pdf"), PartnerJsonText.readStringList(r.getAttachments()));
            FePartnerIdentityRegister empty = service.register(registerCmd("expert", "某专家", null));
            assertEquals("[]", empty.getAttachments(), "空附件按空数组");
            assertTrue(PartnerJsonText.readStringList(empty.getAttachments()).isEmpty());
        }
    }

    // ==================== ② 审批 ====================

    @Test
    void 审批_守卫序() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            assertEquals("注册 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.decide(null, decideCmd(true, null, null))).getMessage());
            assertEquals("注册申请不存在",
                    assertThrows(ServiceException.class, () -> service.decide(999999L, decideCmd(true, null, null))).getMessage());
            Long id = service.register(registerCmd("supplier", "某企业", null)).getId();
            assertEquals("审批信息不能为空",
                    assertThrows(ServiceException.class, () -> service.decide(id, null)).getMessage());
            assertEquals("审批结论不能为空",
                    assertThrows(ServiceException.class, () -> service.decide(id, decideCmd(null, null, null))).getMessage());
            assertEquals("驳回必须写明理由",
                    assertThrows(ServiceException.class, () -> service.decide(id, decideCmd(false, null, null))).getMessage());
            assertEquals("驳回必须写明理由",
                    assertThrows(ServiceException.class, () -> service.decide(id, decideCmd(false, " ", null))).getMessage());
        }
    }

    @Test
    void 审批_通过缺省结论与自定义审核人() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id1 = service.register(registerCmd("supplier", "企业甲", null)).getId();
            FePartnerIdentityRegister r1 = service.decide(id1, decideCmd(true, null, null));
            assertEquals("approved", r1.getStatus());
            assertEquals("资料齐全，核验通过，已入库", r1.getConclusion());
            assertEquals("tester", r1.getDecidedBy(), "缺省审核人取当前登录态");
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), r1.getDecidedAt());

            Long id2 = service.register(registerCmd("dealer", "企业乙", null)).getId();
            FePartnerIdentityRegister r2 = service.decide(id2, decideCmd(true, "核验通过", "审核员甲"));
            assertEquals("approved", r2.getStatus());
            assertEquals("核验通过", r2.getConclusion());
            assertEquals("审核员甲", r2.getDecidedBy());

            Long id3 = service.register(registerCmd("partner", "企业丙", null)).getId();
            PartnerIdentityRegisterDecideCmd cmdNoOption = new PartnerIdentityRegisterDecideCmd();
            cmdNoOption.setPassed(true);
            FePartnerIdentityRegister r3 = service.decide(id3, cmdNoOption);
            assertEquals("approved", r3.getStatus());
            assertEquals("资料齐全，核验通过，已入库", r3.getConclusion());
            assertEquals("tester", r3.getDecidedBy());
        }
    }

    @Test
    void 审批_驳回记录理由() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.register(registerCmd("supplier", "某企业", null)).getId();
            FePartnerIdentityRegister r = service.decide(id, decideCmd(false, "统一社会信用代码不一致", null));
            assertEquals("rejected", r.getStatus());
            assertEquals("统一社会信用代码不一致", r.getRejectReason());
            assertNull(r.getConclusion());
            assertEquals("tester", r.getDecidedBy());
            assertEquals(PortalTradeCalc.formatDate(LocalDate.now()), r.getDecidedAt());
        }
    }

    @Test
    void 审批_乐观锁冲突文案() {
        try (MockedStatic<LoginHelper> login = loginAs()) {
            Long id = service.register(registerCmd("supplier", "某企业", null)).getId();
            registerRepo.failNextUpdate = true;
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.decide(id, decideCmd(true, null, null))).getMessage());
        }
    }

    // ==================== ③ 列表状态过滤与分页 ====================

    @Test
    void 列表_状态过滤与分页归一() {
        seedRegister("supplier", "企业甲", "submitted");
        seedRegister("dealer", "企业乙", "submitted");
        seedRegister("expert", "专家丙", "approved");

        PageResult<FePartnerIdentityRegister> submitted = service.page(1, 10, "submitted");
        assertEquals(2L, submitted.getTotal(), "只看到待审核");
        assertTrue(submitted.getRows().stream().allMatch(r -> "submitted".equals(r.getStatus())));
        assertEquals(3L, service.page(1, 10, null).getTotal(), "status 空不裁剪");

        service.page(0, 0, null);
        assertEquals(1, registerRepo.lastPageNum, "pageNum≤0 归一 1");
        assertEquals(10, registerRepo.lastPageSize, "pageSize≤0 缺省 10");
        service.page(2, 9999, null);
        assertEquals(2, registerRepo.lastPageNum);
        assertEquals(500, registerRepo.lastPageSize, "pageSize 上限 500");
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

    private static PartnerIdentityRegisterCmd registerCmd(String role, String partyName, List<String> attachments) {
        PartnerIdentityRegisterCmd cmd = new PartnerIdentityRegisterCmd();
        cmd.setRole(role);
        cmd.setPartyName(partyName);
        cmd.setAttachments(attachments);
        return cmd;
    }

    private static PartnerIdentityRegisterDecideCmd decideCmd(Boolean passed, String reason, String reviewer) {
        PartnerIdentityRegisterDecideCmd cmd = new PartnerIdentityRegisterDecideCmd();
        cmd.setPassed(passed);
        PartnerIdentityRegisterDecideCmd.Option option = new PartnerIdentityRegisterDecideCmd.Option();
        option.setReason(reason);
        option.setReviewer(reviewer);
        cmd.setOption(option);
        return cmd;
    }

    private Long seedRegister(String role, String partyName, String status) {
        FePartnerIdentityRegister r = new FePartnerIdentityRegister();
        r.setRole(role);
        r.setPartySnapshot(partyName);
        r.setAttachments("[]");
        r.setStatus(status);
        r.setFixHistory("[]");
        r.setSubmittedAt(PortalTradeCalc.formatDate(LocalDate.now()));
        r.setVersion(1);
        r.setDelFlag("0");
        return registerRepo.insert(r);
    }

    // ==================== fake 仓储 ====================

    private static final class FakeRegisterRepository implements FePartnerIdentityRegisterRepository {
        private final Map<Long, FePartnerIdentityRegister> rows = new LinkedHashMap<>();
        private long idSeq = 6300L;
        boolean failNextUpdate;
        int lastPageNum;
        int lastPageSize;
        String lastStatus;

        private List<FePartnerIdentityRegister> alive() {
            return rows.values().stream().filter(r -> !"1".equals(r.getDelFlag())).collect(Collectors.toList());
        }

        @Override
        public PageResult<FePartnerIdentityRegister> selectPage(int pageNum, int pageSize, String status) {
            lastPageNum = pageNum;
            lastPageSize = pageSize;
            lastStatus = status;
            List<FePartnerIdentityRegister> list = alive().stream()
                    .filter(r -> status == null || status.isBlank() || status.equals(r.getStatus()))
                    .collect(Collectors.toList());
            int total = list.size();
            int from = Math.min((pageNum - 1) * pageSize, total);
            int to = Math.min(from + pageSize, total);
            return PageResult.of(new ArrayList<>(list.subList(from, to)), total, pageNum, pageSize);
        }

        @Override
        public FePartnerIdentityRegister selectById(Long id) {
            FePartnerIdentityRegister stored = rows.get(id);
            return stored == null || "1".equals(stored.getDelFlag()) ? null : copy(stored);
        }

        @Override
        public Long insert(FePartnerIdentityRegister entity) {
            if (entity.getId() == null) {
                entity.setId(++idSeq);
            }
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerIdentityRegister entity) {
            if (failNextUpdate) {
                failNextUpdate = false;
                return 0;
            }
            FePartnerIdentityRegister stored = rows.get(entity.getId());
            if (stored == null || !stored.getVersion().equals(entity.getVersion())) {
                return 0;
            }
            entity.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), copy(entity));
            return 1;
        }

        @Override
        public int deleteByIds(Collection<Long> ids) {
            int n = 0;
            for (Long id : ids) {
                FePartnerIdentityRegister r = rows.get(id);
                if (r != null && !"1".equals(r.getDelFlag())) {
                    r.setDelFlag("1");
                    n++;
                }
            }
            return n;
        }

        private static FePartnerIdentityRegister copy(FePartnerIdentityRegister s) {
            FePartnerIdentityRegister d = new FePartnerIdentityRegister();
            d.setId(s.getId());
            d.setRole(s.getRole());
            d.setPartySnapshot(s.getPartySnapshot());
            d.setAttachments(s.getAttachments());
            d.setStatus(s.getStatus());
            d.setConclusion(s.getConclusion());
            d.setRejectReason(s.getRejectReason());
            d.setFixHistory(s.getFixHistory());
            d.setSubmittedAt(s.getSubmittedAt());
            d.setDecidedAt(s.getDecidedAt());
            d.setDecidedBy(s.getDecidedBy());
            d.setAdmissionId(s.getAdmissionId());
            d.setVersion(s.getVersion());
            d.setDelFlag(s.getDelFlag());
            return d;
        }
    }
}
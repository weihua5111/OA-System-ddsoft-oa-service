package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerSensitiveChangeCmd;
import org.flowengine.partner.application.cmd.PartnerSensitiveReviewCmd;
import org.flowengine.partner.application.service.impl.FePartnerSensitiveChangeServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.entity.FePartnerSensitiveChange;
import org.flowengine.partner.domain.query.FePartnerChangeLogQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.query.FePartnerSensitiveChangeQuery;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerSensitiveChangeRepository;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 20261116-chenweihua：伙伴敏感字段变更应用服务的契约口径测试（契约 01 卷资源 sensitiveChange）。
 *
 * <p>钉住的关键规则：create 强制初始化状态/审批字段、oldValue 缺省取主档当前值、
 * 同字段 pending 查重、双人复核固定文案「审批人不能与申请人相同」（契约覆盖 demo）、
 * 冷静期 effectAt=now+coolingHours、读时惰性期满（detail/page 入口 settle）、
 * 期满写主档（tax_no 带全局唯一性查重）+ 流水 fieldName 取字段中文 label。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerSensitiveChangeServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;

    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "变更申请不存在或已删除";
    private static final String SCOPE_MSG = "没有权限操作该伙伴";
    private static final String DUP_CREDIT_MSG = "信用代码已存在，请检查";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter EFFECT_AT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final FakeSensitiveChangeRepository repo = new FakeSensitiveChangeRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FakeChangeLogRepository changeLogRepo = new FakeChangeLogRepository();
    private final FePartnerSensitiveChangeServiceImpl service =
            new FePartnerSensitiveChangeServiceImpl(repo, partnerRepo, changeLogRepo);

    // ==================== create ====================

    @Test
    void 新建_缺省值与强制初始化() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "测试伙伴", "91350200MA34XXXX0A", "6222000000000001");
            PartnerSensitiveChangeCmd cmd = new PartnerSensitiveChangeCmd();
            cmd.setPartnerId(partnerId);
            cmd.setFieldType("bank_account");
            cmd.setNewValue(" 6222000000000002 ");
            Long id = service.create(cmd);

            FePartnerSensitiveChange saved = repo.selectById(id);
            assertEquals("6222000000000001", saved.getOldValue(), "oldValue 缺省取主档当前值");
            assertEquals("6222000000000002", saved.getNewValue(), "newValue 去首尾空白");
            assertEquals("测试员", saved.getSubmitter(), "申请人缺省当前登录昵称");
            assertEquals(LocalDate.now().format(DATE), saved.getSubmitTime(), "申请时间缺省当日");
            assertEquals(24, saved.getCoolingHours(), "冷静期缺省 24 小时");
            assertEquals("pending", saved.getStatus());
            assertEquals("", saved.getApprover());
            assertEquals("", saved.getApproveTime());
            assertEquals(Boolean.FALSE, saved.getDualConfirmed());
            assertEquals(Boolean.FALSE, saved.getNotifyOldContact());
            assertEquals("", saved.getEffectAt());
            assertEquals(1, saved.getVersion());
            assertEquals("0", saved.getDelFlag());
        }
    }

    @Test
    void 新建_守卫序_文案逐字() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("变更申请信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());

            PartnerSensitiveChangeCmd noPartner = new PartnerSensitiveChangeCmd();
            assertEquals("所属伙伴不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noPartner)).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "测试伙伴", "91350200MA34XXXX0A", null);
            PartnerSensitiveChangeCmd badField = baseCmd(partnerId);
            badField.setFieldType("phone");
            assertEquals("不支持变更该字段",
                    assertThrows(ServiceException.class, () -> service.create(badField)).getMessage());

            PartnerSensitiveChangeCmd noValue = baseCmd(partnerId);
            noValue.setNewValue("   ");
            assertEquals("请填写变更后的值",
                    assertThrows(ServiceException.class, () -> service.create(noValue)).getMessage());

            PartnerSensitiveChangeCmd badDate = baseCmd(partnerId);
            badDate.setSubmitTime("2026/11/16");
            assertEquals("申请时间格式不正确，应为 yyyy-MM-dd",
                    assertThrows(ServiceException.class, () -> service.create(badDate)).getMessage());
        }
    }

    @Test
    void 新建_同字段pending查重_不同字段放行() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "测试伙伴", "91350200MA34XXXX0A", null);
            service.create(baseCmd(partnerId));
            assertEquals("该字段已有待复核的变更申请，请先处理完再提新单",
                    assertThrows(ServiceException.class, () -> service.create(baseCmd(partnerId))).getMessage());

            PartnerSensitiveChangeCmd otherField = baseCmd(partnerId);
            otherField.setFieldType("tax_no");
            otherField.setNewValue("91350200MA34XXXX0B");
            assertNotNull(service.create(otherField), "不同字段不冲突");
        }
    }

    @Test
    void 新建_父伙伴越权_拒绝403() {
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT, "别家伙伴", "91350200MA34XXXX0C", null);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.create(baseCmd(othersPartner)));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
        }
    }

    // ==================== update（通用 PUT 安全硬化） ====================

    @Test
    void 修改_仅pending可改_只动四个字段() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "测试伙伴", "91350200MA34XXXX0A", "6222000000000001");
            Long id = service.create(baseCmd(partnerId));

            PartnerSensitiveChangeCmd cmd = baseCmd(partnerId);
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setNewValue(" 6222000000000003 ");
            cmd.setReason("账号升级");
            cmd.setCoolingHours(48);
            cmd.setFieldType("tax_no");
            cmd.setSubmitter("别人");
            service.update(cmd);

            FePartnerSensitiveChange saved = repo.selectById(id);
            assertEquals("6222000000000003", saved.getNewValue());
            assertEquals("账号升级", saved.getReason());
            assertEquals(48, saved.getCoolingHours());
            assertEquals("bank_account", saved.getFieldType(), "fieldType PUT 时忽略");
            assertEquals("测试员", saved.getSubmitter(), "submitter PUT 时忽略");
            assertEquals("pending", saved.getStatus(), "状态永不接受客户端入参");
            assertEquals(2, saved.getVersion());

            PartnerSensitiveChangeCmd blankValue = baseCmd(partnerId);
            blankValue.setId(id);
            blankValue.setVersion(2);
            blankValue.setNewValue("   ");
            assertEquals("请填写变更后的值",
                    assertThrows(ServiceException.class, () -> service.update(blankValue)).getMessage());

            PartnerSensitiveChangeCmd noVersion = baseCmd(partnerId);
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());
        }
    }

    @Test
    void 修改_已处理的申请不可修改() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "测试伙伴", "91350200MA34XXXX0A", null);
            Long id = service.create(baseCmd(partnerId));
            service.approve(reviewCmd(id, "王五"));

            PartnerSensitiveChangeCmd cmd = baseCmd(partnerId);
            cmd.setId(id);
            cmd.setVersion(repo.selectById(id).getVersion());
            cmd.setNewValue("6222000000000009");
            assertEquals("已处理的变更申请不可修改",
                    assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
        }
    }

    // ==================== approve ====================

    @Test
    void 通过_双人复核与冷静期_固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "测试伙伴", "91350200MA34XXXX0A", null);
            Long id = service.create(baseCmd(partnerId));

            PartnerSensitiveReviewCmd noApprover = new PartnerSensitiveReviewCmd();
            noApprover.setId(id);
            assertEquals("请填写审批人",
                    assertThrows(ServiceException.class, () -> service.approve(noApprover)).getMessage());

            PartnerSensitiveReviewCmd selfApprove = reviewCmd(id, " 测试员 ");
            assertEquals("审批人不能与申请人相同",
                    assertThrows(ServiceException.class, () -> service.approve(selfApprove)).getMessage());

            String msg = service.approve(reviewCmd(id, " 王五 "));
            assertEquals("已通过并进入 24 小时冷静期，届时生效", msg);

            FePartnerSensitiveChange saved = repo.selectById(id);
            assertEquals("cooling", saved.getStatus());
            assertEquals("王五", saved.getApprover());
            assertEquals(LocalDate.now().format(DATE), saved.getApproveTime());
            assertEquals(Boolean.TRUE, saved.getDualConfirmed());
            assertEquals(Boolean.TRUE, saved.getNotifyOldContact(), "通过时通知旧联系人（防 BEC）");
            LocalDateTime expected = LocalDateTime.now().plusHours(24);
            LocalDateTime effectAt = LocalDateTime.parse(saved.getEffectAt(), EFFECT_AT);
            assertTrue(effectAt.isAfter(expected.minusMinutes(1)) && effectAt.isBefore(expected.plusMinutes(1)),
                    "effectAt=now+coolingHours（分钟精度）");

            assertEquals("该变更已处理，无需重复审批",
                    assertThrows(ServiceException.class, () -> service.approve(reviewCmd(id, "赵六"))).getMessage());
        }
    }

    @Test
    void 期满_零冷静期_detail触发流转_三类字段写主档与流水() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "测试伙伴", "91350200MA34XXXX0A", "6222000000000001");

            PartnerSensitiveChangeCmd bank = baseCmd(partnerId);
            bank.setCoolingHours(0);
            Long bankId = service.create(bank);
            PartnerSensitiveChangeCmd payee = baseCmd(partnerId);
            payee.setFieldType("payee_name");
            payee.setNewValue("新收款主体");
            payee.setCoolingHours(0);
            Long payeeId = service.create(payee);
            PartnerSensitiveChangeCmd tax = baseCmd(partnerId);
            tax.setFieldType("tax_no");
            tax.setNewValue("91350200MA34XXXX0B");
            tax.setCoolingHours(0);
            Long taxId = service.create(tax);

            assertEquals("已通过并进入 0 小时冷静期，届时生效", service.approve(reviewCmd(bankId, "王五")));
            service.approve(reviewCmd(payeeId, "王五"));
            service.approve(reviewCmd(taxId, "王五"));

            // effectAt=now（分钟精度向下取整）≤ now ⇒ detail 入口读时惰性期满
            assertEquals("effective", service.detail(bankId).getStatus());
            assertEquals("effective", service.detail(payeeId).getStatus());
            assertEquals("effective", service.detail(taxId).getStatus());

            FePartner partner = partnerRepo.selectById(partnerId);
            assertEquals("6222000000000002", partner.getBankAccount());
            assertEquals("新收款主体", partner.getName());
            assertEquals("91350200MA34XXXX0B", partner.getCreditCode());

            List<FePartnerChangeLog> logs = changeLogRepo.all();
            assertEquals(3, logs.size());
            assertEquals("敏感变更", logs.get(0).getChangeType());
            assertEquals("银行账号", logs.get(0).getFieldName(), "流水 fieldName 取字段中文 label");
            assertEquals("6222000000000001", logs.get(0).getOldValue());
            assertEquals("6222000000000002", logs.get(0).getNewValue());
            assertEquals("收款主体名称", logs.get(1).getFieldName());
            assertEquals("纳税人识别号", logs.get(2).getFieldName());
        }
    }

    @Test
    void 期满_tax_no撞信用代码_报固定文案且不落主档() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerA = partnerRepo.seed(ME, MY_DEPT, "甲伙伴", "91350200MA34XXXX0A", null);
            partnerRepo.seed(ME, MY_DEPT, "乙伙伴", "91350200MA34XXXX0B", null);

            PartnerSensitiveChangeCmd cmd = baseCmd(partnerA);
            cmd.setFieldType("tax_no");
            cmd.setNewValue("91350200MA34XXXX0B");
            cmd.setCoolingHours(0);
            Long id = service.create(cmd);
            service.approve(reviewCmd(id, "王五"));

            assertEquals(DUP_CREDIT_MSG,
                    assertThrows(ServiceException.class, () -> service.detail(id)).getMessage());
            assertEquals("91350200MA34XXXX0A", partnerRepo.selectById(partnerA).getCreditCode(),
                    "冲突时主档不得被写入");
            assertEquals("cooling", repo.selectById(id).getStatus(), "冲突时申请仍停在 cooling");
        }
    }

    // ==================== reject ====================

    @Test
    void 驳回_原因必填落remark_通知旧联系人() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "测试伙伴", "91350200MA34XXXX0A", null);
            Long id = service.create(baseCmd(partnerId));

            PartnerSensitiveReviewCmd noReason = reviewCmd(id, "王五");
            assertEquals("驳回必须填写原因",
                    assertThrows(ServiceException.class, () -> service.reject(noReason)).getMessage());

            PartnerSensitiveReviewCmd cmd = reviewCmd(id, "王五");
            cmd.setReason(" 信息可疑 ");
            assertEquals("已驳回：信息可疑", service.reject(cmd));

            FePartnerSensitiveChange saved = repo.selectById(id);
            assertEquals("rejected", saved.getStatus());
            assertEquals("王五", saved.getApprover());
            assertEquals(LocalDate.now().format(DATE), saved.getApproveTime());
            assertEquals(Boolean.TRUE, saved.getNotifyOldContact(), "驳回时也要通知旧联系人");
            assertEquals("信息可疑", saved.getRemark(), "驳回原因落 remark 内部列");
            assertTrue(changeLogRepo.all().isEmpty(), "驳回不写主档也不写流水");
        }
    }

    // ==================== detail / remove / page ====================

    @Test
    void 详情_不存在与越权() {
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT, "别家伙伴", "91350200MA34XXXX0C", null);
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            id = service.create(baseCmd(othersPartner));
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.detail(424242L)).getMessage());
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(id));
            assertEquals(403, ex.getCode());
        }
    }

    @Test
    void 删除_逻辑删除_不存在整批拒绝() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT, "测试伙伴", "91350200MA34XXXX0A", null);
            Long id = service.create(baseCmd(partnerId));
            assertEquals("请选择要删除的变更申请",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(NOT_FOUND_MSG,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(id, 424242L))).getMessage());
            assertNotNull(repo.selectById(id));

            service.remove(List.of(id));
            assertNull(repo.selectById(id));
            assertEquals("1", repo.raw(id).getDelFlag());
        }
    }

    @Test
    void 列表_读时惰性期满_scope收敛() {
        Long mine = partnerRepo.seed(ME, MY_DEPT, "我的伙伴", "91350200MA34XXXX0A", "6222000000000001");
        Long others = partnerRepo.seed(OTHER, OTHER_DEPT, "别家伙伴", "91350200MA34XXXX0C", null);
        Long id;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerSensitiveChangeCmd cmd = baseCmd(mine);
            cmd.setCoolingHours(0);
            id = service.create(cmd);
            service.approve(reviewCmd(id, "王五"));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(baseCmd(others));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PageResult<FePartnerSensitiveChange> result = service.page(1, 10, null);
            assertEquals(List.of(mine), repo.lastScopePartnerIds);
            assertEquals(1, result.getTotal());
            assertEquals("effective", result.getRows().get(0).getStatus(), "列表入口先把到点的 cooling 流转掉");
            assertEquals("6222000000000002", partnerRepo.selectById(mine).getBankAccount());
        }
    }

    @Test
    void 列表_无可访问伙伴_空页且不打仓储() {
        partnerRepo.seed(ME, MY_DEPT, "测试伙伴", "91350200MA34XXXX0A", null);
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            PageResult<FePartnerSensitiveChange> result = service.page(1, 10, null);
            assertEquals(0, result.getTotal());
            assertTrue(result.getRows().isEmpty());
            assertNull(repo.lastScopePartnerIds, "空集合时不应调用仓储分页（避免非法 IN ()）");
        }
    }

    // ==================== 工具 ====================

    private static PartnerSensitiveChangeCmd baseCmd(Long partnerId) {
        PartnerSensitiveChangeCmd cmd = new PartnerSensitiveChangeCmd();
        cmd.setPartnerId(partnerId);
        cmd.setFieldType("bank_account");
        cmd.setNewValue("6222000000000002");
        return cmd;
    }

    private static PartnerSensitiveReviewCmd reviewCmd(Long id, String approver) {
        PartnerSensitiveReviewCmd cmd = new PartnerSensitiveReviewCmd();
        cmd.setId(id);
        cmd.setApprover(approver);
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

    /** 主档仓储 fake：敏感变更要用 selectById/update/countByCreditCode/selectIdsForScope，其余不参与 */
    private static final class FakePartnerRepository implements FePartnerRepository {

        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5000L;

        Long seed(Long ownerId, Long deptId, String name, String creditCode, String bankAccount) {
            Long id = ++idSeq;
            FePartner p = new FePartner();
            p.setId(id);
            p.setOwnerId(ownerId);
            p.setDeptId(deptId);
            p.setName(name);
            p.setCreditCode(creditCode);
            p.setBankAccount(bankAccount);
            p.setVersion(1);
            p.setDelFlag("0");
            rows.put(id, p);
            return id;
        }

        @Override
        public FePartner selectById(Long id) {
            FePartner stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public int update(FePartner entity) {
            FePartner stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartner next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            long count = 0;
            for (FePartner row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (Objects.equals(row.getId(), excludeId)) {
                    continue;
                }
                if (Objects.equals(row.getCreditCode(), creditCode)) {
                    count++;
                }
            }
            return count;
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            List<Long> ids = new ArrayList<>();
            for (FePartner row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !Objects.equals(row.getOwnerId(), ownerId)) {
                    continue;
                }
                if (deptId != null && !Objects.equals(row.getDeptId(), deptId)) {
                    continue;
                }
                ids.add(row.getId());
            }
            return ids;
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("敏感变更测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("敏感变更测试用 seed 播种主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("敏感变更测试不删主档");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("敏感变更测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("敏感变更测试不按归属查伙伴");
        }

        private static FePartner copy(FePartner src) {
            FePartner dst = new FePartner();
            dst.setId(src.getId());
            dst.setOwnerId(src.getOwnerId());
            dst.setDeptId(src.getDeptId());
            dst.setName(src.getName());
            dst.setCreditCode(src.getCreditCode());
            dst.setBankAccount(src.getBankAccount());
            dst.setVersion(src.getVersion());
            dst.setDelFlag(src.getDelFlag());
            return dst;
        }
    }

    /** 敏感变更仓储 fake：防御性拷贝 + 乐观锁 + 逻辑删 + pending 查重 */
    private static final class FakeSensitiveChangeRepository implements FePartnerSensitiveChangeRepository {

        private final Map<Long, FePartnerSensitiveChange> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        List<Long> lastScopePartnerIds;

        @Override
        public FePartnerSensitiveChange selectById(Long id) {
            FePartnerSensitiveChange stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartnerSensitiveChange> selectPage(int pageNum, int pageSize, FePartnerSensitiveChangeQuery query,
                                                               List<Long> scopePartnerIds) {
            this.lastScopePartnerIds = scopePartnerIds;
            List<FePartnerSensitiveChange> alive = new ArrayList<>();
            for (FePartnerSensitiveChange row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (scopePartnerIds != null && !scopePartnerIds.contains(row.getPartnerId())) {
                    continue;
                }
                alive.add(copy(row));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FePartnerSensitiveChange entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerSensitiveChange entity) {
            FePartnerSensitiveChange stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerSensitiveChange next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartnerSensitiveChange stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        @Override
        public FePartnerSensitiveChange selectPendingByPartnerIdAndFieldType(Long partnerId, String fieldType) {
            for (FePartnerSensitiveChange row : rows.values()) {
                if (!"1".equals(row.getDelFlag())
                        && Objects.equals(row.getPartnerId(), partnerId)
                        && Objects.equals(row.getFieldType(), fieldType)
                        && "pending".equals(row.getStatus())) {
                    return copy(row);
                }
            }
            return null;
        }

        @Override
        public List<FePartnerSensitiveChange> selectByPartnerIds(List<Long> partnerIds) {
            List<FePartnerSensitiveChange> result = new ArrayList<>();
            for (FePartnerSensitiveChange row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (partnerIds == null || (row.getPartnerId() != null && partnerIds.contains(row.getPartnerId()))) {
                    result.add(copy(row));
                }
            }
            return result;
        }

        FePartnerSensitiveChange raw(Long id) {
            return rows.get(id);
        }

        private static FePartnerSensitiveChange copy(FePartnerSensitiveChange src) {
            FePartnerSensitiveChange dst = new FePartnerSensitiveChange();
            dst.setId(src.getId());
            dst.setPartnerId(src.getPartnerId());
            dst.setFieldType(src.getFieldType());
            dst.setOldValue(src.getOldValue());
            dst.setNewValue(src.getNewValue());
            dst.setReason(src.getReason());
            dst.setSubmitter(src.getSubmitter());
            dst.setSubmitTime(src.getSubmitTime());
            dst.setStatus(src.getStatus());
            dst.setApprover(src.getApprover());
            dst.setApproveTime(src.getApproveTime());
            dst.setDualConfirmed(src.getDualConfirmed());
            dst.setNotifyOldContact(src.getNotifyOldContact());
            dst.setCoolingHours(src.getCoolingHours());
            dst.setEffectAt(src.getEffectAt());
            dst.setVersion(src.getVersion());
            dst.setRemark(src.getRemark());
            dst.setDelFlag(src.getDelFlag());
            dst.setTenantId(src.getTenantId());
            dst.setCreateBy(src.getCreateBy());
            dst.setCreateTime(src.getCreateTime());
            dst.setUpdateBy(src.getUpdateBy());
            dst.setUpdateTime(src.getUpdateTime());
            return dst;
        }
    }

    /** 流水仓储 fake：只写不改端口，insert 真实 + all() 观察副作用，其余方法不参与 */
    private static final class FakeChangeLogRepository implements FePartnerChangeLogRepository {

        private final List<FePartnerChangeLog> rows = new ArrayList<>();
        private long idSeq = 3000L;

        @Override
        public Long insert(FePartnerChangeLog entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.add(entity);
            return id;
        }

        List<FePartnerChangeLog> all() {
            return new ArrayList<>(rows);
        }

        @Override
        public FePartnerChangeLog selectById(Long id) {
            throw new UnsupportedOperationException("敏感变更测试不按 id 查流水");
        }

        @Override
        public PageResult<FePartnerChangeLog> selectPage(int pageNum, int pageSize, FePartnerChangeLogQuery query,
                                                         List<Long> scopePartnerIds) {
            throw new UnsupportedOperationException("敏感变更测试不使用流水分页");
        }

        @Override
        public List<FePartnerChangeLog> selectByPartnerId(Long partnerId) {
            throw new UnsupportedOperationException("敏感变更测试不按伙伴查流水");
        }
    }
}
package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerAdmissionCmd;
import org.flowengine.partner.application.cmd.PartnerAdmissionReviewCmd;
import org.flowengine.partner.application.service.impl.FePartnerAdmissionServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAdmission;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.entity.PartnerRoleItem;
import org.flowengine.partner.domain.query.FePartnerAdmissionQuery;
import org.flowengine.partner.domain.query.FePartnerChangeLogQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerAdmissionRepository;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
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
 * 20261115-chenweihua：伙伴准入申请应用服务契约口径测试（契约 01 卷资源 admission，owner 档子资源）。
 * 钉住：admissionNo 服务端生成、create 仅许 draft/submitted、孤儿申请仅超管、
 * 审核状态机（仅 submitted 可审、意见必填）、通过→主档 qualified+角色 active+流水、
 * 驳回→仅改申请状态（契约优先于 demo 偏差）、通用 update 不碰状态机、固定文案逐字。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerAdmissionServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "准入申请不存在或已删除";
    private static final String SCOPE_MSG = "没有权限操作该伙伴";
    private static final ObjectMapper JSON = new ObjectMapper();

    private final FakeAdmissionRepository repo = new FakeAdmissionRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FakeChangeLogRepository changeLogRepo = new FakeChangeLogRepository();
    private final FePartnerAdmissionServiceImpl service =
            new FePartnerAdmissionServiceImpl(repo, partnerRepo, changeLogRepo);

    @Test
    void 新建_缺省draft_admissionNo服务端生成_版本置1() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "auditing", null);
            Long id = service.create(baseCmd(pid));
            FePartnerAdmission saved = repo.selectById(id);
            assertNotNull(saved);
            assertEquals("draft", saved.getStatus(), "未传 status 缺省 draft");
            assertTrue(saved.getAdmissionNo().startsWith("ADM"), "admissionNo 服务端生成 ADM 前缀");
            assertEquals("manual", saved.getSource(), "未传 source 缺省 manual");
            assertEquals(1, saved.getVersion());
            assertNull(saved.getSubmitDate(), "draft 不置提交日期");
        }
    }

    @Test
    void 新建_submitted缺省提交日期为当天() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "auditing", null);
            PartnerAdmissionCmd cmd = baseCmd(pid);
            cmd.setStatus("submitted");
            Long id = service.create(cmd);
            assertEquals(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
                    repo.selectById(id).getSubmitDate());
        }
    }

    @Test
    void 新建_非法状态与必填缺失_报中文() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "auditing", null);
            PartnerAdmissionCmd approved = baseCmd(pid);
            approved.setStatus("approved");
            assertEquals("准入状态取值非法：approved",
                    assertThrows(ServiceException.class, () -> service.create(approved)).getMessage());

            PartnerAdmissionCmd noName = baseCmd(pid);
            noName.setPartnerName(" ");
            assertEquals("伙伴名称不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noName)).getMessage());

            PartnerAdmissionCmd noRole = baseCmd(pid);
            noRole.setRoleType(null);
            assertEquals("申请角色不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noRole)).getMessage());

            PartnerAdmissionCmd badRole = baseCmd(pid);
            badRole.setRoleType("vip");
            assertEquals("申请角色取值非法：vip",
                    assertThrows(ServiceException.class, () -> service.create(badRole)).getMessage());

            PartnerAdmissionCmd badSource = baseCmd(pid);
            badSource.setSource("web");
            assertEquals("来源取值非法：web",
                    assertThrows(ServiceException.class, () -> service.create(badSource)).getMessage());
        }
    }

    @Test
    void 新建_孤儿申请仅超管可建() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerAdmissionCmd cmd = baseCmd(null);
            ServiceException ex = assertThrows(ServiceException.class, () -> service.create(cmd));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
        }
        try (MockedStatic<LoginHelper> login = superAdmin()) {
            Long id = service.create(baseCmd(null));
            assertNull(repo.selectById(id).getPartnerId(), "超管可建孤儿申请（邀请转正前）");
        }
    }

    @Test
    void 审核通过_主档qualified_角色active_写流水() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "auditing",
                    "[{\"type\":\"supplier\",\"grade\":\"B\",\"status\":\"inactive\"}]");
            PartnerAdmissionCmd cmd = baseCmd(pid);
            cmd.setStatus("submitted");
            Long id = service.create(cmd);

            service.review(reviewCmd(id, true, "资质齐全，同意准入"));

            FePartnerAdmission saved = repo.selectById(id);
            assertEquals("approved", saved.getStatus());
            assertEquals("测试员", saved.getReviewBy());
            assertNotNull(saved.getReviewTime());
            assertEquals("资质齐全，同意准入", saved.getReviewOpinion());

            FePartner parent = partnerRepo.selectById(pid);
            assertEquals("qualified", parent.getStatus(), "通过后主档置 qualified");
            PartnerRoleItem[] roles = JSON.readValue(parent.getRoles(), PartnerRoleItem[].class);
            assertEquals(1, roles.length);
            assertEquals("supplier", roles[0].getType());
            assertEquals("active", roles[0].getStatus(), "对应角色置 active");
            assertEquals("B", roles[0].getGrade(), "已有角色保留原等级");

            List<FePartnerChangeLog> logs = changeLogRepo.all();
            assertEquals(1, logs.size(), "主档状态流转必须留痕");
            assertEquals("准入", logs.get(0).getChangeType());
            assertEquals("准入审核", logs.get(0).getFieldName());
            assertEquals("auditing", logs.get(0).getOldValue());
            assertEquals("通过（supplier）", logs.get(0).getNewValue());
        }
    }

    @Test
    void 审核通过_伙伴无该角色_按demo口径补C级active() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "auditing", null);
            PartnerAdmissionCmd cmd = baseCmd(pid);
            cmd.setStatus("submitted");
            Long id = service.create(cmd);

            service.review(reviewCmd(id, true, "同意"));

            FePartner parent = partnerRepo.selectById(pid);
            PartnerRoleItem[] roles = JSON.readValue(parent.getRoles(), PartnerRoleItem[].class);
            assertEquals(1, roles.length);
            assertEquals("supplier", roles[0].getType());
            assertEquals("C", roles[0].getGrade(), "无该角色按 demo 口径补 C 级");
            assertEquals("active", roles[0].getStatus());
            assertEquals(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
                    roles[0].getQualifiedDate());
        }
    }

    @Test
    void 审核驳回_仅改申请状态_不改主档不写流水() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "auditing", null);
            PartnerAdmissionCmd cmd = baseCmd(pid);
            cmd.setStatus("submitted");
            Long id = service.create(cmd);

            service.review(reviewCmd(id, false, "资质过期，驳回"));

            assertEquals("rejected", repo.selectById(id).getStatus());
            assertEquals("auditing", partnerRepo.selectById(pid).getStatus(),
                    "契约只要求申请 rejected，不改主档（契约优先于 demo 偏差）");
            assertTrue(changeLogRepo.all().isEmpty(), "驳回不写主档流水");
        }
    }

    @Test
    void 审核_非submitted拒绝_意见必填文案区分() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "auditing", null);
            Long draftId = service.create(baseCmd(pid));
            assertEquals("只有已提交的准入申请可以审核",
                    assertThrows(ServiceException.class,
                            () -> service.review(reviewCmd(draftId, true, "同意"))).getMessage());

            PartnerAdmissionCmd cmd = baseCmd(pid);
            cmd.setStatus("submitted");
            Long id = service.create(cmd);
            assertEquals("请填写审核意见",
                    assertThrows(ServiceException.class,
                            () -> service.review(reviewCmd(id, true, " "))).getMessage());
            assertEquals("驳回准入申请必须填写意见",
                    assertThrows(ServiceException.class,
                            () -> service.review(reviewCmd(id, false, null))).getMessage());
        }
    }

    @Test
    void 修改_不碰状态机与admissionNo_version纪律() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long pid = partnerRepo.seed(ME, MY_DEPT, "auditing", null);
            Long id = service.create(baseCmd(pid));
            String admissionNo = repo.selectById(id).getAdmissionNo();

            PartnerAdmissionCmd noVer = baseCmd(pid);
            noVer.setId(id);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVer)).getMessage());

            PartnerAdmissionCmd cmd = baseCmd(pid);
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setStatus("approved"); // 恶意入参：通用 update 不得改状态
            cmd.setPartnerName("改名后的申请主体");
            service.update(cmd);
            FePartnerAdmission saved = repo.selectById(id);
            assertEquals("draft", saved.getStatus(), "通用 update 不碰 status（状态机）");
            assertEquals(admissionNo, saved.getAdmissionNo(), "admissionNo 系统生成不可改");
            assertEquals("改名后的申请主体", saved.getPartnerName());
            assertEquals(2, saved.getVersion());
        }
    }

    @Test
    void 列表_默认scope收敛_超管all不收敛() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long minePid = partnerRepo.seed(ME, MY_DEPT, "auditing", null);
            partnerRepo.seed(OTHER, OTHER_DEPT, "auditing", null);
            service.page(1, 10, null);
            assertEquals(List.of(minePid), repo.lastScopePartnerIds);
        }
        try (MockedStatic<LoginHelper> login = superAdmin()) {
            service.page(1, 10, new FePartnerAdmissionQuery().setScope("all"));
            assertNull(repo.lastScopePartnerIds, "超管 all 不收敛");
        }
    }

    @Test
    void 删除_混入越权id_整批拒绝() {
        Long mine;
        Long others;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mine = service.create(baseCmd(partnerRepo.seed(ME, MY_DEPT, "auditing", null)));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            others = service.create(baseCmd(partnerRepo.seed(OTHER, OTHER_DEPT, "auditing", null)));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("请选择要删除的准入申请",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.remove(List.of(mine, others)));
            assertEquals(403, ex.getCode());
            assertNotNull(repo.selectById(mine));
            service.remove(List.of(mine));
            assertNull(repo.selectById(mine));
        }
    }

    // ==================== 工具 ====================

    private static PartnerAdmissionCmd baseCmd(Long partnerId) {
        PartnerAdmissionCmd cmd = new PartnerAdmissionCmd();
        cmd.setPartnerId(partnerId);
        cmd.setPartnerName("测试准入主体");
        cmd.setRoleType("supplier");
        return cmd;
    }

    private static PartnerAdmissionReviewCmd reviewCmd(Long id, boolean approved, String opinion) {
        PartnerAdmissionReviewCmd cmd = new PartnerAdmissionReviewCmd();
        cmd.setId(id);
        cmd.setApproved(approved);
        cmd.setOpinion(opinion);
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

    /** 主档仓储 fake：准入服务用 selectById / selectIdsForScope / update（审核通过改主档） */
    private static final class FakePartnerRepository implements FePartnerRepository {

        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5000L;

        Long seed(Long ownerId, Long deptId, String status, String roles) {
            Long id = ++idSeq;
            FePartner p = new FePartner();
            p.setId(id);
            p.setName("伙伴" + id);
            p.setOwnerId(ownerId);
            p.setDeptId(deptId);
            p.setStatus(status);
            p.setRoles(roles);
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
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("准入测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("准入测试用 seed 播种主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("准入测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("准入测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("准入测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("准入测试不按归属查伙伴");
        }

        private static FePartner copy(FePartner src) {
            FePartner dst = new FePartner();
            dst.setId(src.getId());
            dst.setName(src.getName());
            dst.setOwnerId(src.getOwnerId());
            dst.setDeptId(src.getDeptId());
            dst.setStatus(src.getStatus());
            dst.setRoles(src.getRoles());
            dst.setVersion(src.getVersion());
            dst.setDelFlag(src.getDelFlag());
            dst.setUpdateBy(src.getUpdateBy());
            dst.setUpdateTime(src.getUpdateTime());
            return dst;
        }
    }

    /** 准入仓储 fake：防御性拷贝 + 乐观锁 + 逻辑删 */
    private static final class FakeAdmissionRepository implements FePartnerAdmissionRepository {

        private final Map<Long, FePartnerAdmission> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        List<Long> lastScopePartnerIds;

        @Override
        public FePartnerAdmission selectById(Long id) {
            FePartnerAdmission stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartnerAdmission> selectPage(int pageNum, int pageSize, FePartnerAdmissionQuery query,
                                                         List<Long> scopePartnerIds) {
            this.lastScopePartnerIds = scopePartnerIds;
            List<FePartnerAdmission> alive = new ArrayList<>();
            for (FePartnerAdmission row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (scopePartnerIds != null && row.getPartnerId() != null
                        && !scopePartnerIds.contains(row.getPartnerId())) {
                    continue;
                }
                if (scopePartnerIds != null && row.getPartnerId() == null) {
                    continue; // 孤儿申请不在任何伙伴集合内，非超管列表自然排除
                }
                alive.add(copy(row));
            }
            return PageResult.of(alive, alive.size(), pageNum, pageSize);
        }

        @Override
        public Long insert(FePartnerAdmission entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerAdmission entity) {
            FePartnerAdmission stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerAdmission next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartnerAdmission stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        @Override
        public List<FePartnerAdmission> selectByPartnerIds(List<Long> partnerIds) {
            if (partnerIds != null && partnerIds.isEmpty()) {
                return List.of();
            }
            List<FePartnerAdmission> alive = new ArrayList<>();
            for (FePartnerAdmission row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (partnerIds != null && (row.getPartnerId() == null || !partnerIds.contains(row.getPartnerId()))) {
                    continue;
                }
                alive.add(copy(row));
            }
            return alive;
        }

        private static FePartnerAdmission copy(FePartnerAdmission src) {
            FePartnerAdmission dst = new FePartnerAdmission();
            dst.setId(src.getId());
            dst.setAdmissionNo(src.getAdmissionNo());
            dst.setPartnerId(src.getPartnerId());
            dst.setPartnerName(src.getPartnerName());
            dst.setRoleType(src.getRoleType());
            dst.setSource(src.getSource());
            dst.setStatus(src.getStatus());
            dst.setSubmitDate(src.getSubmitDate());
            dst.setReviewBy(src.getReviewBy());
            dst.setReviewTime(src.getReviewTime());
            dst.setReviewOpinion(src.getReviewOpinion());
            dst.setScore(src.getScore());
            dst.setFormData(src.getFormData());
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

    /** 流水仓储 fake：副作用留痕断言用 */
    private static final class FakeChangeLogRepository implements FePartnerChangeLogRepository {

        private final Map<Long, FePartnerChangeLog> rows = new LinkedHashMap<>();
        private long idSeq = 9000L;

        List<FePartnerChangeLog> all() {
            return new ArrayList<>(rows.values());
        }

        @Override
        public FePartnerChangeLog selectById(Long id) {
            return rows.get(id);
        }

        @Override
        public PageResult<FePartnerChangeLog> selectPage(int pageNum, int pageSize, FePartnerChangeLogQuery query,
                                                         List<Long> scopePartnerIds) {
            throw new UnsupportedOperationException("准入测试不查流水分页");
        }

        @Override
        public Long insert(FePartnerChangeLog entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, entity);
            return id;
        }

        @Override
        public List<FePartnerChangeLog> selectByPartnerId(Long partnerId) {
            List<FePartnerChangeLog> matched = new ArrayList<>();
            for (FePartnerChangeLog row : rows.values()) {
                if (!"1".equals(row.getDelFlag()) && Objects.equals(row.getPartnerId(), partnerId)) {
                    matched.add(row);
                }
            }
            return matched;
        }
    }
}
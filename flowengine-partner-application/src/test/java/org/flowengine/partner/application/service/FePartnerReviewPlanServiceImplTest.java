package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerReviewCompleteCmd;
import org.flowengine.partner.application.cmd.PartnerReviewPlanCmd;
import org.flowengine.partner.application.service.impl.FePartnerReviewPlanServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.entity.FePartnerQualification;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.domain.query.FePartnerChangeLogQuery;
import org.flowengine.partner.domain.query.FePartnerQualificationQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.query.FePartnerReviewPlanQuery;
import org.flowengine.partner.domain.repository.FePartnerChangeLogRepository;
import org.flowengine.partner.domain.repository.FePartnerQualificationRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerReviewPlanRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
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
 * 20261116-chenweihua：伙伴复审计划应用服务的契约口径测试（契约 01 卷资源 reviewPlan）。
 *
 * <p>钉住的关键规则：通用 PUT 无状态机守卫（pending→in_progress 走 PUT）、
 * complete 仅 in_progress 可完成 + notes/score 必填、done + lastReviewDate=当日 + nextReviewDate=当日+30、
 * 资质失效联动（归属同一伙伴校验 + 去重 + 各写一条资质流水，先 expired 后 revoked）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerReviewPlanServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;

    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND_MSG = "复审计划不存在或已删除";
    private static final String SCOPE_MSG = "没有权限操作该伙伴";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final FakeReviewPlanRepository repo = new FakeReviewPlanRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FakeQualificationRepository qualificationRepo = new FakeQualificationRepository();
    private final FakeChangeLogRepository changeLogRepo = new FakeChangeLogRepository();
    private final FePartnerReviewPlanServiceImpl service =
            new FePartnerReviewPlanServiceImpl(repo, partnerRepo, qualificationRepo, changeLogRepo);

    // ==================== create ====================

    @Test
    void 新建_缺省状态pending_版本置1() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));
            FePartnerReviewPlan saved = repo.selectById(id);
            assertEquals("pending", saved.getStatus(), "未传 status 默认 pending");
            assertEquals("annual", saved.getReviewType());
            assertEquals(1, saved.getVersion());
            assertEquals("0", saved.getDelFlag());
            assertEquals("tester", saved.getCreateBy());
            assertNotNull(saved.getCreateTime());
        }
    }

    @Test
    void 新建_守卫序_文案逐字() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("复审计划信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());

            PartnerReviewPlanCmd noPartner = new PartnerReviewPlanCmd();
            assertEquals("所属伙伴不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noPartner)).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            PartnerReviewPlanCmd noType = new PartnerReviewPlanCmd();
            noType.setPartnerId(partnerId);
            assertEquals("复审类型不能为空",
                    assertThrows(ServiceException.class, () -> service.create(noType)).getMessage());

            PartnerReviewPlanCmd badType = baseCmd(partnerId);
            badType.setReviewType("monthly");
            assertEquals("复审类型取值非法：monthly",
                    assertThrows(ServiceException.class, () -> service.create(badType)).getMessage());

            PartnerReviewPlanCmd badStatus = baseCmd(partnerId);
            badStatus.setStatus("archived");
            assertEquals("复审状态取值非法：archived",
                    assertThrows(ServiceException.class, () -> service.create(badStatus)).getMessage());

            PartnerReviewPlanCmd badResult = baseCmd(partnerId);
            badResult.setResult("ok");
            assertEquals("复审结论取值非法：ok",
                    assertThrows(ServiceException.class, () -> service.create(badResult)).getMessage());

            PartnerReviewPlanCmd badScore = baseCmd(partnerId);
            badScore.setScore(new BigDecimal("101"));
            assertEquals("得分必须在 0 ~ 100 之间",
                    assertThrows(ServiceException.class, () -> service.create(badScore)).getMessage());

            PartnerReviewPlanCmd badDate = baseCmd(partnerId);
            badDate.setLastReviewDate("2026/11/16");
            assertEquals("上次复审日期格式不正确，应为 yyyy-MM-dd",
                    assertThrows(ServiceException.class, () -> service.create(badDate)).getMessage());
            PartnerReviewPlanCmd badNext = baseCmd(partnerId);
            badNext.setNextReviewDate("20261116");
            assertEquals("下次复审日期格式不正确，应为 yyyy-MM-dd",
                    assertThrows(ServiceException.class, () -> service.create(badNext)).getMessage());
        }
    }

    @Test
    void 新建_父伙伴不存在与越权() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerReviewPlanCmd cmd = baseCmd(424242L);
            assertEquals("伙伴不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.create(cmd)).getMessage());
        }
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> service.create(baseCmd(othersPartner)));
            assertEquals(403, ex.getCode());
            assertEquals(SCOPE_MSG, ex.getMessage());
        }
    }

    // ==================== update（通用 PUT，无状态机守卫） ====================

    @Test
    void 修改_无状态机守卫_pending可直接进复审中() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));

            PartnerReviewPlanCmd cmd = baseCmd(partnerId);
            cmd.setId(id);
            cmd.setVersion(1);
            cmd.setStatus("in_progress");
            cmd.setReviewer("李四");
            service.update(cmd);

            FePartnerReviewPlan saved = repo.selectById(id);
            assertEquals("in_progress", saved.getStatus(), "pending→in_progress 无专用端点，走通用 PUT");
            assertEquals("李四", saved.getReviewer());
            assertEquals(2, saved.getVersion());
        }
    }

    @Test
    void 修改_缺version与陈旧version_报固定文案() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));

            PartnerReviewPlanCmd noVersion = baseCmd(partnerId);
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());

            PartnerReviewPlanCmd stale = baseCmd(partnerId);
            stale.setId(id);
            stale.setVersion(99);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            assertEquals(1, repo.selectById(id).getVersion());
        }
    }

    // ==================== complete ====================

    @Test
    void 完成_守卫序_文案逐字() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("复审计划 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.complete(null)).getMessage());

            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));

            PartnerReviewCompleteCmd cmd = new PartnerReviewCompleteCmd();
            cmd.setId(id);
            cmd.setNotes("结论");
            cmd.setScore(new BigDecimal("88"));
            assertEquals("只有复审中的计划可以完成",
                    assertThrows(ServiceException.class, () -> service.complete(cmd)).getMessage());

            startReview(id, partnerId);
            PartnerReviewCompleteCmd noNotes = new PartnerReviewCompleteCmd();
            noNotes.setId(id);
            noNotes.setScore(new BigDecimal("88"));
            assertEquals("请填写复审结论",
                    assertThrows(ServiceException.class, () -> service.complete(noNotes)).getMessage());

            PartnerReviewCompleteCmd noScore = new PartnerReviewCompleteCmd();
            noScore.setId(id);
            noScore.setNotes("结论");
            assertEquals("得分必须在 0 ~ 100 之间",
                    assertThrows(ServiceException.class, () -> service.complete(noScore)).getMessage());
            noScore.setScore(new BigDecimal("-1"));
            assertEquals("得分必须在 0 ~ 100 之间",
                    assertThrows(ServiceException.class, () -> service.complete(noScore)).getMessage());

            PartnerReviewCompleteCmd badResult = new PartnerReviewCompleteCmd();
            badResult.setId(id);
            badResult.setNotes("结论");
            badResult.setScore(new BigDecimal("88"));
            badResult.setResult("ok");
            assertEquals("复审结论取值非法：ok",
                    assertThrows(ServiceException.class, () -> service.complete(badResult)).getMessage());
        }
    }

    @Test
    void 完成_副作用_done与日期滚动_资质联动去重留痕() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long otherPartner = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));
            startReview(id, partnerId);

            Long q1 = seedQualification(partnerId, "valid");
            Long q2 = seedQualification(partnerId, "valid");
            Long qOther = seedQualification(otherPartner, "valid");

            PartnerReviewCompleteCmd cmd = new PartnerReviewCompleteCmd();
            cmd.setId(id);
            cmd.setResult("conditional");
            cmd.setScore(new BigDecimal("88"));
            cmd.setNotes(" 需要整改 ");
            cmd.setExpiredQualificationIds(java.util.Arrays.asList(q1, q1, null));
            cmd.setRevokedQualificationIds(List.of(q2));
            service.complete(cmd);

            FePartnerReviewPlan saved = repo.selectById(id);
            assertEquals("done", saved.getStatus());
            assertEquals("conditional", saved.getResult());
            assertEquals(0, new BigDecimal("88").compareTo(saved.getScore()));
            assertEquals("需要整改", saved.getNotes(), "notes 去首尾空白");
            LocalDate today = LocalDate.now();
            assertEquals(today.format(DATE), saved.getLastReviewDate(), "上次复审日期=当日");
            assertEquals(today.plusDays(30).format(DATE), saved.getNextReviewDate(), "下次复审日期=当日+30");
            assertEquals(3, saved.getVersion(), "create=1 → PUT=2 → complete=3");

            assertEquals("expired", qualificationRepo.selectById(q1).getStatus());
            assertEquals("revoked", qualificationRepo.selectById(q2).getStatus());
            assertEquals("valid", qualificationRepo.selectById(qOther).getStatus(), "未列入联动的资质不动");

            List<FePartnerChangeLog> logs = changeLogRepo.all();
            assertEquals(2, logs.size(), "去重 + null 跳过后每资质一条流水");
            assertEquals("资质", logs.get(0).getChangeType());
            assertEquals("资质状态", logs.get(0).getFieldName());
            assertEquals("valid", logs.get(0).getOldValue());
            assertEquals("expired", logs.get(0).getNewValue(), "先 expired 后 revoked");
            assertEquals(partnerId, logs.get(0).getPartnerId());
            assertEquals("revoked", logs.get(1).getNewValue());
            assertEquals("测试员", logs.get(0).getOperator());
        }
    }

    @Test
    void 完成_联动守卫_资质不存在与跨伙伴() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long otherPartner = partnerRepo.seed(ME, MY_DEPT);
            // 两条独立计划：complete 先落 done 再联动，fake 无事务回滚，
            // 同一计划第二次 complete 会被「只有复审中的计划可以完成」先拦下
            Long id1 = service.create(baseCmd(partnerId));
            startReview(id1, partnerId);
            Long id2 = service.create(baseCmd(partnerId));
            startReview(id2, partnerId);
            Long qOther = seedQualification(otherPartner, "valid");

            PartnerReviewCompleteCmd cmd = new PartnerReviewCompleteCmd();
            cmd.setId(id1);
            cmd.setResult("pass");
            cmd.setScore(new BigDecimal("90"));
            cmd.setNotes("结论");
            cmd.setExpiredQualificationIds(List.of(424242L));
            assertEquals("资质不存在或已删除",
                    assertThrows(ServiceException.class, () -> service.complete(cmd)).getMessage());

            cmd.setId(id2);
            cmd.setExpiredQualificationIds(List.of(qOther));
            assertEquals("资质不属于该伙伴，无法联动",
                    assertThrows(ServiceException.class, () -> service.complete(cmd)).getMessage());
        }
    }

    // ==================== detail / remove / page ====================

    @Test
    void 详情_不存在与越权() {
        Long othersPartner = partnerRepo.seed(OTHER, OTHER_DEPT);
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
            Long partnerId = partnerRepo.seed(ME, MY_DEPT);
            Long id = service.create(baseCmd(partnerId));
            assertEquals("请选择要删除的复审计划",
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
    void 列表_scope收敛_空scope短路() {
        Long mine = partnerRepo.seed(ME, MY_DEPT);
        Long others = partnerRepo.seed(OTHER, OTHER_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(baseCmd(mine));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            service.create(baseCmd(others));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PageResult<FePartnerReviewPlan> result = service.page(1, 10, null);
            assertEquals(List.of(mine), repo.lastScopePartnerIds);
            assertEquals(1, result.getTotal());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            // OTHER 名下有 others 伙伴，换无伙伴场景：直接断言 mine 档收敛正确即可
            PageResult<FePartnerReviewPlan> result = service.page(1, 10, null);
            assertEquals(List.of(others), repo.lastScopePartnerIds);
            assertEquals(1, result.getTotal());
        }
    }

    @Test
    void 列表_无可访问伙伴_空页且不打仓储() {
        partnerRepo.seed(ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            PageResult<FePartnerReviewPlan> result = service.page(1, 10, null);
            assertEquals(0, result.getTotal());
            assertTrue(result.getRows().isEmpty());
            assertNull(repo.lastScopePartnerIds, "空集合时不应调用仓储分页（避免非法 IN ()）");
        }
    }

    // ==================== 工具 ====================

    private static PartnerReviewPlanCmd baseCmd(Long partnerId) {
        PartnerReviewPlanCmd cmd = new PartnerReviewPlanCmd();
        cmd.setPartnerId(partnerId);
        cmd.setReviewType("annual");
        return cmd;
    }

    /** pending→in_progress 走通用 PUT（契约：无专用开始端点） */
    private void startReview(Long id, Long partnerId) {
        PartnerReviewPlanCmd cmd = baseCmd(partnerId);
        cmd.setId(id);
        cmd.setVersion(repo.selectById(id).getVersion());
        cmd.setStatus("in_progress");
        service.update(cmd);
    }

    private Long seedQualification(Long partnerId, String status) {
        FePartnerQualification qual = new FePartnerQualification();
        qual.setPartnerId(partnerId);
        qual.setStatus(status);
        qual.setVersion(1);
        qual.setDelFlag("0");
        return qualificationRepo.insert(qual);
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

    /** 主档仓储 fake：复审服务只用 selectById 与 selectIdsForScope，其余方法不参与 */
    private static final class FakePartnerRepository implements FePartnerRepository {

        private final Map<Long, FePartner> rows = new LinkedHashMap<>();
        private long idSeq = 5000L;

        Long seed(Long ownerId, Long deptId) {
            Long id = ++idSeq;
            FePartner p = new FePartner();
            p.setId(id);
            p.setOwnerId(ownerId);
            p.setDeptId(deptId);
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
            FePartner copy = new FePartner();
            copy.setId(stored.getId());
            copy.setOwnerId(stored.getOwnerId());
            copy.setDeptId(stored.getDeptId());
            copy.setDelFlag(stored.getDelFlag());
            return copy;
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
            throw new UnsupportedOperationException("复审测试不使用主档分页");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("复审测试用 seed 播种主档");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("复审测试不改主档");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("复审测试不删主档");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("复审测试不查信用代码");
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            throw new UnsupportedOperationException("复审测试不批量查伙伴");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("复审测试不按归属查伙伴");
        }
    }

    /** 复审计划仓储 fake：防御性拷贝 + 乐观锁 + 逻辑删 */
    private static final class FakeReviewPlanRepository implements FePartnerReviewPlanRepository {

        private final Map<Long, FePartnerReviewPlan> rows = new LinkedHashMap<>();
        private long idSeq = 1000L;
        List<Long> lastScopePartnerIds;

        @Override
        public FePartnerReviewPlan selectById(Long id) {
            FePartnerReviewPlan stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public PageResult<FePartnerReviewPlan> selectPage(int pageNum, int pageSize, FePartnerReviewPlanQuery query,
                                                          List<Long> scopePartnerIds) {
            this.lastScopePartnerIds = scopePartnerIds;
            List<FePartnerReviewPlan> alive = new ArrayList<>();
            for (FePartnerReviewPlan row : rows.values()) {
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
        public Long insert(FePartnerReviewPlan entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerReviewPlan entity) {
            FePartnerReviewPlan stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerReviewPlan next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int count = 0;
            for (Long id : ids) {
                FePartnerReviewPlan stored = rows.get(id);
                if (stored != null && !"1".equals(stored.getDelFlag())) {
                    stored.setDelFlag("1");
                    count++;
                }
            }
            return count;
        }

        @Override
        public List<FePartnerReviewPlan> selectByPartnerId(Long partnerId) {
            List<FePartnerReviewPlan> result = new ArrayList<>();
            for (FePartnerReviewPlan row : rows.values()) {
                if (!"1".equals(row.getDelFlag()) && Objects.equals(row.getPartnerId(), partnerId)) {
                    result.add(copy(row));
                }
            }
            return result;
        }

        @Override
        public List<FePartnerReviewPlan> selectByPartnerIds(List<Long> partnerIds) {
            List<FePartnerReviewPlan> result = new ArrayList<>();
            for (FePartnerReviewPlan row : rows.values()) {
                if ("1".equals(row.getDelFlag())) {
                    continue;
                }
                if (partnerIds == null || (row.getPartnerId() != null && partnerIds.contains(row.getPartnerId()))) {
                    result.add(copy(row));
                }
            }
            return result;
        }

        FePartnerReviewPlan raw(Long id) {
            return rows.get(id);
        }

        private static FePartnerReviewPlan copy(FePartnerReviewPlan src) {
            FePartnerReviewPlan dst = new FePartnerReviewPlan();
            dst.setId(src.getId());
            dst.setPartnerId(src.getPartnerId());
            dst.setReviewType(src.getReviewType());
            dst.setLastReviewDate(src.getLastReviewDate());
            dst.setNextReviewDate(src.getNextReviewDate());
            dst.setReviewer(src.getReviewer());
            dst.setStatus(src.getStatus());
            dst.setResult(src.getResult());
            dst.setScore(src.getScore());
            dst.setNotes(src.getNotes());
            dst.setVersion(src.getVersion());
            dst.setProcessInstId(src.getProcessInstId());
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

    /** 资质仓储 fake：联动只用 selectById / update / insert（播种），其余方法不参与 */
    private static final class FakeQualificationRepository implements FePartnerQualificationRepository {

        private final Map<Long, FePartnerQualification> rows = new LinkedHashMap<>();
        private long idSeq = 2000L;

        @Override
        public FePartnerQualification selectById(Long id) {
            FePartnerQualification stored = rows.get(id);
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return null;
            }
            return copy(stored);
        }

        @Override
        public Long insert(FePartnerQualification entity) {
            Long id = ++idSeq;
            entity.setId(id);
            rows.put(id, copy(entity));
            return id;
        }

        @Override
        public int update(FePartnerQualification entity) {
            FePartnerQualification stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag())) {
                return 0;
            }
            if (!Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerQualification next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public PageResult<FePartnerQualification> selectPage(int pageNum, int pageSize, FePartnerQualificationQuery query,
                                                             List<Long> scopePartnerIds) {
            throw new UnsupportedOperationException("复审测试不使用资质分页");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("复审测试不删资质");
        }

        @Override
        public List<FePartnerQualification> selectByPartnerId(Long partnerId) {
            throw new UnsupportedOperationException("复审测试不按伙伴查资质");
        }

        @Override
        public List<FePartnerQualification> selectByPartnerIds(List<Long> partnerIds) {
            throw new UnsupportedOperationException("复审测试不批量查资质");
        }

        @Override
        public int reassignPartnerId(Long fromPartnerId, Long toPartnerId) {
            throw new UnsupportedOperationException("复审测试不做合并转移");
        }

        private static FePartnerQualification copy(FePartnerQualification src) {
            FePartnerQualification dst = new FePartnerQualification();
            dst.setId(src.getId());
            dst.setPartnerId(src.getPartnerId());
            dst.setQualType(src.getQualType());
            dst.setQualName(src.getQualName());
            dst.setCertNo(src.getCertNo());
            dst.setIssueOrg(src.getIssueOrg());
            dst.setIssueDate(src.getIssueDate());
            dst.setExpireDate(src.getExpireDate());
            dst.setStatus(src.getStatus());
            dst.setFileName(src.getFileName());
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
            throw new UnsupportedOperationException("复审测试不按 id 查流水");
        }

        @Override
        public PageResult<FePartnerChangeLog> selectPage(int pageNum, int pageSize, FePartnerChangeLogQuery query,
                                                         List<Long> scopePartnerIds) {
            throw new UnsupportedOperationException("复审测试不使用流水分页");
        }

        @Override
        public List<FePartnerChangeLog> selectByPartnerId(Long partnerId) {
            throw new UnsupportedOperationException("复审测试不按伙伴查流水");
        }
    }
}
package org.flowengine.partner.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.partner.application.cmd.PartnerAuthReasonCmd;
import org.flowengine.partner.application.cmd.PartnerAuthRenewalCmd;
import org.flowengine.partner.application.cmd.PartnerAuthRenewalReviewCmd;
import org.flowengine.partner.application.cmd.PartnerAuthorizationCmd;
import org.flowengine.partner.application.cmd.PartnerChannelOrderCmd;
import org.flowengine.partner.application.cmd.PartnerChannelOrderSettleCmd;
import org.flowengine.partner.application.dto.PartnerAuthHealthDTO;
import org.flowengine.partner.application.service.impl.FePartnerAuthorizationServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerAuthRenewal;
import org.flowengine.partner.domain.entity.FePartnerAuthorization;
import org.flowengine.partner.domain.entity.FePartnerChannelOrder;
import org.flowengine.partner.domain.entity.FePartnerCredit;
import org.flowengine.partner.domain.query.FePartnerAuthorizationQuery;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerAuthRenewalRepository;
import org.flowengine.partner.domain.repository.FePartnerAuthorizationRepository;
import org.flowengine.partner.domain.repository.FePartnerChannelOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerCreditRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

/**
 * 经销授权应用服务契约口径测试（契约 03 卷 §3.2 专项族 authorization，真源 demo/authorization.ts）。
 * 钉住 create 守卫序与文案、授信台账 upsert 副作用（limit=active 授权合计、存量行保留 used/terms/status）、
 * 续期 floor/重复申请/复核人≠申请人、状态动作守卫、checkOrder 下单拦截与额度占用/释放、
 * health 只输出异常、父伙伴 owner 档范围守卫。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerAuthorizationServiceImplTest {

    private static final Long ME = 7001L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER = 8002L;
    private static final Long OTHER_DEPT = 4002L;
    private static final Long P1 = 90001L;
    private static final Long P2 = 90002L;
    private static final Long P3 = 90003L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String SCOPE_DENIED = "没有权限操作该伙伴";
    private static final LocalDate TODAY = LocalDate.now();
    private static final String FROM = TODAY.minusDays(30).toString();
    private static final String TO = TODAY.plusDays(30).toString();
    private static final String AUTH_NO_1 = "AUTH-" + TODAY.getYear() + "-0001";

    private final FakeAuthorizationRepository authRepo = new FakeAuthorizationRepository();
    private final FakeRenewalRepository renewalRepo = new FakeRenewalRepository();
    private final FakeChannelOrderRepository orderRepo = new FakeChannelOrderRepository();
    private final FakeCreditRepository creditRepo = new FakeCreditRepository();
    private final FakePartnerRepository partnerRepo = new FakePartnerRepository();
    private final FePartnerAuthorizationServiceImpl service =
            new FePartnerAuthorizationServiceImpl(authRepo, renewalRepo, orderRepo, creditRepo, partnerRepo);

    // ==================== 创建 ====================

    @Test
    void 创建_默认值与授信台账副作用() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(cmd(P1));
            FePartnerAuthorization e = authRepo.selectById(id);
            assertEquals(AUTH_NO_1, e.getAuthNo());
            assertEquals("active", e.getStatus());
            assertEquals("[\"华东\"]", e.getRegions());
            assertEquals("[\"整机\"]", e.getLines());
            assertEquals(1, e.getVersion());
            assertEquals("0", e.getDelFlag());
            assertEquals("测试员", e.getUpdatedBy(), "业务 updatedBy=昵称");
            assertEquals("tester", e.getCreateBy(), "审计列=登录账号");
            assertEquals(TODAY.toString(), e.getUpdatedAt());

            FePartnerCredit credit = creditRepo.selectByPartnerId(P1);
            assertNotNull(credit, "create 副作用建台账");
            assertEquals("简称" + P1, credit.getDealer(), "dealer=主档简称");
            assertEquals(bd("100"), credit.getLimit());
            assertEquals(BigDecimal.ZERO, credit.getUsed());
            assertEquals("月结30", credit.getTerms());
            assertEquals("normal", credit.getStatus());
            assertEquals(ME, credit.getOwnerId(), "归属继承父伙伴");
            assertEquals(MY_DEPT, credit.getDeptId());
            assertEquals(1, credit.getVersion());
        }
    }

    @Test
    void 创建_守卫序文案() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        partnerRepo.seedStatus(P2, ME, MY_DEPT, "pending");
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("授权信息不能为空",
                    assertThrows(ServiceException.class, () -> service.create(null)).getMessage());
            PartnerAuthorizationCmd noPartner = cmd(P1);
            noPartner.setPartnerId(null);
            assertEquals("请先选择伙伴", assertThrows(ServiceException.class, () -> service.create(noPartner)).getMessage());
            PartnerAuthorizationCmd unknown = cmd(999999L);
            assertEquals("请先选择伙伴", assertThrows(ServiceException.class, () -> service.create(unknown)).getMessage());
            PartnerAuthorizationCmd notQualified = cmd(P2);
            assertEquals("只有「合格」状态的伙伴可以新建授权（当前主档状态不允许）",
                    assertThrows(ServiceException.class, () -> service.create(notQualified)).getMessage());
            PartnerAuthorizationCmd noRegions = cmd(P1);
            noRegions.setRegions(List.of(" "));
            assertEquals("授权区域与产品线至少各选一项",
                    assertThrows(ServiceException.class, () -> service.create(noRegions)).getMessage());
            PartnerAuthorizationCmd badPeriod = cmd(P1);
            badPeriod.setValidTo(FROM);
            assertEquals("失效日必须晚于生效日",
                    assertThrows(ServiceException.class, () -> service.create(badPeriod)).getMessage());
            PartnerAuthorizationCmd zeroLimit = cmd(P1);
            zeroLimit.setCreditLimit(BigDecimal.ZERO);
            assertEquals("授信额度必须大于 0",
                    assertThrows(ServiceException.class, () -> service.create(zeroLimit)).getMessage());
            PartnerAuthorizationCmd badGrade = cmd(P1);
            badGrade.setGrade("vip");
            assertEquals("授权等级非法", assertThrows(ServiceException.class, () -> service.create(badGrade)).getMessage());
        }
    }

    @Test
    void 创建_区域产品线归一与重叠查重() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerAuthorizationCmd first = cmd(P1);
            first.setRegions(List.of(" 华东 ", "华东", ""));
            Long id = service.create(first);
            assertEquals("[\"华东\"]", authRepo.selectById(id).getRegions(), "trim+去重+去空");

            PartnerAuthorizationCmd overlap = cmd(P1);
            assertEquals("与生效授权 " + AUTH_NO_1 + " 的区域/产品线重叠，不允许重复授权",
                    assertThrows(ServiceException.class, () -> service.create(overlap)).getMessage());
            // 仅区域重叠或仅产品线重叠不拦
            PartnerAuthorizationCmd otherLine = cmd(P1);
            otherLine.setLines(List.of("配件"));
            assertNotNull(service.create(otherLine));
            PartnerAuthorizationCmd otherRegion = cmd(P1);
            otherRegion.setRegions(List.of("华南"));
            assertNotNull(service.create(otherRegion));
        }
    }

    @Test
    void 创建_越权伙伴403() {
        partnerRepo.seed(P1, OTHER, OTHER_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.create(cmd(P1))).getMessage());
        }
    }

    @Test
    void 创建_台账存量行保留used_terms_status_合计含新行() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        FePartnerCredit existing = new FePartnerCredit();
        existing.setPartnerId(P1);
        existing.setDealer("旧简称");
        existing.setLimit(bd("50"));
        existing.setUsed(bd("20"));
        existing.setTerms("月结60");
        existing.setStatus("warning");
        existing.setOwnerId(ME);
        existing.setDeptId(MY_DEPT);
        existing.setDelFlag("0");
        existing.setVersion(1);
        creditRepo.insert(existing);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            service.create(cmd(P1));
            FePartnerCredit credit = creditRepo.selectByPartnerId(P1);
            assertEquals(bd("100"), credit.getLimit(), "limit=全部 active 授权合计（含新行）");
            assertEquals(bd("20"), credit.getUsed(), "存量 used 保留");
            assertEquals("月结60", credit.getTerms());
            assertEquals("warning", credit.getStatus());
            assertEquals("旧简称", credit.getDealer(), "存量行不改 dealer");
            assertEquals(2, credit.getVersion());

            PartnerAuthorizationCmd second = cmd(P1);
            second.setRegions(List.of("华南"));
            second.setCreditLimit(bd("50"));
            service.create(second);
            assertEquals(bd("150"), creditRepo.selectByPartnerId(P1).getLimit(), "第二笔授权累加");
        }
    }

    @Test
    void 创建_台账乐观锁冲突整体报错() {
        // fake 无事务回滚：本用例用独立伙伴，避免污染其它用例的台账断言
        partnerRepo.seed(P3, ME, MY_DEPT);
        FePartnerCredit existing = new FePartnerCredit();
        existing.setPartnerId(P3);
        existing.setDealer("简称" + P3);
        existing.setLimit(BigDecimal.ZERO);
        existing.setUsed(BigDecimal.ZERO);
        existing.setTerms("月结30");
        existing.setStatus("normal");
        existing.setDelFlag("0");
        existing.setVersion(1);
        creditRepo.insert(existing);
        creditRepo.failNextUpdate = true;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.create(cmd(P3))).getMessage());
        }
    }

    // ==================== 修改 / 删除 / 详情 / 列表 ====================

    @Test
    void 修改_部分更新与版本冲突_partnerId不可变更() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        partnerRepo.seed(P2, ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long id = service.create(cmd(P1));
            PartnerAuthorizationCmd partial = new PartnerAuthorizationCmd();
            partial.setId(id);
            partial.setVersion(1);
            partial.setCreditLimit(bd("200"));
            partial.setPartnerId(P2);
            service.update(partial);
            FePartnerAuthorization e = authRepo.selectById(id);
            assertEquals(bd("200"), e.getCreditLimit());
            assertEquals(P1, e.getPartnerId(), "partnerId 以存量为准");
            assertEquals("[\"华东\"]", e.getRegions(), "null 字段不改");
            assertEquals(2, e.getVersion());

            PartnerAuthorizationCmd noVersion = new PartnerAuthorizationCmd();
            noVersion.setId(id);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(noVersion)).getMessage());
            PartnerAuthorizationCmd stale = new PartnerAuthorizationCmd();
            stale.setId(id);
            stale.setVersion(99);
            assertEquals(CONFLICT_MSG, assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());
            PartnerAuthorizationCmd emptyRegions = new PartnerAuthorizationCmd();
            emptyRegions.setId(id);
            emptyRegions.setVersion(2);
            emptyRegions.setRegions(List.of());
            assertEquals("授权区域与产品线至少各选一项",
                    assertThrows(ServiceException.class, () -> service.update(emptyRegions)).getMessage());
            assertEquals("授权 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.update(null)).getMessage());
        }
    }

    @Test
    void 删除_批量与父伙伴范围守卫() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        partnerRepo.seed(P2, OTHER, OTHER_DEPT);
        Long mineId;
        Long foreignId;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mineId = service.create(cmd(P1));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(cmd(P2));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("请选择要删除的授权",
                    assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
            assertEquals(SCOPE_DENIED,
                    assertThrows(ServiceException.class, () -> service.remove(List.of(mineId, foreignId))).getMessage());
            assertNotNull(authRepo.selectById(mineId), "批量遇越权整批不落库");
            service.remove(List.of(mineId));
            assertEquals("授权记录不存在", assertThrows(ServiceException.class, () -> service.detail(mineId)).getMessage());
        }
    }

    @Test
    void 详情与列表_范围口径与partnerName填充() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        partnerRepo.seed(P2, OTHER, OTHER_DEPT);
        partnerRepo.seed(P3, OTHER, MY_DEPT);
        Long mineId;
        Long foreignId;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            mineId = service.create(cmd(P1));
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            foreignId = service.create(cmd(P2));
            service.create(cmd(P3));
        }
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            FePartnerAuthorization detail = service.detail(mineId);
            assertEquals("简称" + P1, detail.getPartnerName(), "partnerName=主档简称");
            assertEquals(SCOPE_DENIED, assertThrows(ServiceException.class, () -> service.detail(foreignId)).getMessage());
            assertEquals("授权记录不存在", assertThrows(ServiceException.class, () -> service.detail(999999L)).getMessage());
            assertEquals("授权 id 不能为空", assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());

            assertEquals(1, service.page(1, 10, null).getTotal(), "默认 mine");
            FePartnerAuthorizationQuery dept = new FePartnerAuthorizationQuery();
            dept.setScope("dept");
            assertEquals(2, service.page(1, 10, dept).getTotal());
            FePartnerAuthorizationQuery all = new FePartnerAuthorizationQuery();
            all.setScope("all");
            assertEquals(1, service.page(1, 10, all).getTotal(), "非超管 all 降级 mine");
            PageResult<FePartnerAuthorization> capped = service.page(0, 9999, null);
            assertEquals(1, capped.getPageNum());
            assertEquals(500, capped.getPageSize());
        }
        try (MockedStatic<LoginHelper> login = loginAsAdmin()) {
            FePartnerAuthorizationQuery all = new FePartnerAuthorizationQuery();
            all.setScope("all");
            assertEquals(3, service.page(1, 10, all).getTotal(), "超管 all 不收敛");
            assertNotNull(service.detail(foreignId), "超管放行");
        }
    }

    // ==================== 续期 ====================

    @Test
    void 续期申请_守卫序与成功() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long authId = service.create(cmd(P1));
            assertEquals("授权 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.applyRenewal(new PartnerAuthRenewalCmd())).getMessage());
            PartnerAuthRenewalCmd unknown = renewalCmd(999999L);
            assertEquals("授权记录不存在", assertThrows(ServiceException.class, () -> service.applyRenewal(unknown)).getMessage());

            PartnerAuthRenewalCmd noReason = renewalCmd(authId);
            noReason.setReason(" ");
            assertEquals("请填写续期原因，审批需要依据",
                    assertThrows(ServiceException.class, () -> service.applyRenewal(noReason)).getMessage());
            PartnerAuthRenewalCmd notLater = renewalCmd(authId);
            notLater.setNewValidTo(TO);
            assertEquals("续期后的失效日必须晚于 " + TO,
                    assertThrows(ServiceException.class, () -> service.applyRenewal(notLater)).getMessage());

            String msg = service.applyRenewal(renewalCmd(authId));
            assertEquals("续期申请已提交，审批通过后才会延长有效期", msg);
            FePartnerAuthRenewal renewal = renewalRepo.selectByAuthId(authId).get(0);
            assertEquals("pending", renewal.getStatus());
            assertEquals(TO, renewal.getOldValidTo());
            assertEquals(TODAY.plusDays(90).toString(), renewal.getNewValidTo());
            assertEquals("测试员", renewal.getApplicant());
            assertEquals(TODAY.toString(), renewal.getAppliedAt());

            assertEquals("该授权已有待审批的续期申请，请先处理完再提新单",
                    assertThrows(ServiceException.class, () -> service.applyRenewal(renewalCmd(authId))).getMessage());
            assertEquals(List.of(renewal.getId()),
                    service.renewals(authId).stream().map(FePartnerAuthRenewal::getId).toList());
        }
    }

    @Test
    void 续期申请_暂停终止拦截_过期授权floor为今天() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long authId = service.create(cmd(P1));
            service.suspend(reasonCmd(authId, "渠道整顿"));
            assertEquals("暂停中的授权不能申请续期，请先解除暂停",
                    assertThrows(ServiceException.class, () -> service.applyRenewal(renewalCmd(authId))).getMessage());
            service.resume(reasonCmd(authId, null));
            service.terminate(reasonCmd(authId, "合作结束"));
            assertEquals("已终止的授权不能续期",
                    assertThrows(ServiceException.class, () -> service.applyRenewal(renewalCmd(authId))).getMessage());

            // 过期授权：floor=max(validTo, today)=today
            PartnerAuthorizationCmd expiredCmd = cmd(P1);
            expiredCmd.setRegions(List.of("华南"));
            expiredCmd.setValidFrom(TODAY.minusDays(60).toString());
            expiredCmd.setValidTo(TODAY.minusDays(1).toString());
            Long expiredId = service.create(expiredCmd);
            PartnerAuthRenewalCmd notLaterThanToday = renewalCmd(expiredId);
            notLaterThanToday.setNewValidTo(TODAY.toString());
            assertEquals("续期后的失效日必须晚于 " + TODAY,
                    assertThrows(ServiceException.class, () -> service.applyRenewal(notLaterThanToday)).getMessage());
            assertNotNull(service.applyRenewal(renewalCmd(expiredId)));
        }
    }

    @Test
    void 续期审核_复核人守卫与通过回写() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long authId = service.create(cmd(P1));
            service.applyRenewal(renewalCmd(authId));
            Long renewalId = renewalRepo.selectByAuthId(authId).get(0).getId();

            PartnerAuthRenewalReviewCmd noId = new PartnerAuthRenewalReviewCmd();
            assertEquals("续期申请 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.reviewRenewal(noId)).getMessage());
            PartnerAuthRenewalReviewCmd unknown = reviewCmd(999999L, true, "审核员", "同意");
            assertEquals("续期申请不存在", assertThrows(ServiceException.class, () -> service.reviewRenewal(unknown)).getMessage());
            PartnerAuthRenewalReviewCmd noOpinion = reviewCmd(renewalId, true, "审核员", " ");
            assertEquals("请填写审批意见，留痕不能为空",
                    assertThrows(ServiceException.class, () -> service.reviewRenewal(noOpinion)).getMessage());
            PartnerAuthRenewalReviewCmd samePerson = reviewCmd(renewalId, true, "测试员", "同意");
            assertEquals("复核人不能与申请人相同",
                    assertThrows(ServiceException.class, () -> service.reviewRenewal(samePerson)).getMessage());
            PartnerAuthRenewalReviewCmd defaultReviewer = reviewCmd(renewalId, true, null, "同意");
            assertEquals("复核人不能与申请人相同",
                    assertThrows(ServiceException.class, () -> service.reviewRenewal(defaultReviewer)).getMessage(),
                    "reviewer 缺省=当前登录人展示名");

            String msg = service.reviewRenewal(reviewCmd(renewalId, true, "审核员", "同意续期"));
            assertEquals("续期已通过，有效期已延长", msg);
            FePartnerAuthRenewal renewal = renewalRepo.selectById(renewalId);
            assertEquals("approved", renewal.getStatus());
            assertEquals("审核员", renewal.getReviewer());
            assertEquals("同意续期", renewal.getOpinion());
            FePartnerAuthorization auth = authRepo.selectById(authId);
            assertEquals(TODAY.plusDays(90).toString(), auth.getValidTo(), "通过回写有效期");
            assertEquals("active", auth.getStatus());
            assertEquals("审核员", auth.getUpdatedBy());
            assertEquals("只有待审批的续期申请可以处理",
                    assertThrows(ServiceException.class,
                            () -> service.reviewRenewal(reviewCmd(renewalId, true, "审核员", "同意"))).getMessage());
        }
    }

    @Test
    void 续期审核_驳回保持原状() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long authId = service.create(cmd(P1));
            service.applyRenewal(renewalCmd(authId));
            Long renewalId = renewalRepo.selectByAuthId(authId).get(0).getId();
            String msg = service.reviewRenewal(reviewCmd(renewalId, false, "审核员", "材料不足"));
            assertEquals("续期已驳回，授权保持原状", msg);
            assertEquals("rejected", renewalRepo.selectById(renewalId).getStatus());
            assertEquals(TO, authRepo.selectById(authId).getValidTo(), "驳回不改有效期");
        }
    }

    // ==================== 状态动作 ====================

    @Test
    void 暂停_解除_终止_守卫与文案() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long authId = service.create(cmd(P1));
            assertEquals("授权 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.suspend(new PartnerAuthReasonCmd())).getMessage());
            PartnerAuthReasonCmd noReason = reasonCmd(authId, " ");
            assertEquals("请填写暂停原因，渠道需要知道依据",
                    assertThrows(ServiceException.class, () -> service.suspend(noReason)).getMessage());
            assertEquals("授权 " + AUTH_NO_1 + " 已暂停，期间下单将被拦截", service.suspend(reasonCmd(authId, "渠道整顿")));
            FePartnerAuthorization suspended = authRepo.selectById(authId);
            assertEquals("suspended", suspended.getStatus());
            assertEquals("渠道整顿", suspended.getSuspendReason());
            assertEquals("只有生效中的授权可以暂停",
                    assertThrows(ServiceException.class, () -> service.suspend(reasonCmd(authId, "再停一次"))).getMessage());

            assertEquals("授权 " + AUTH_NO_1 + " 已恢复生效", service.resume(reasonCmd(authId, null)));
            FePartnerAuthorization resumed = authRepo.selectById(authId);
            assertEquals("active", resumed.getStatus());
            assertNull(resumed.getSuspendReason(), "解除暂停清原因");
            assertEquals("只有暂停中的授权可以解除暂停",
                    assertThrows(ServiceException.class, () -> service.resume(reasonCmd(authId, null))).getMessage());

            PartnerAuthReasonCmd noTerminateReason = reasonCmd(authId, "");
            assertEquals("请填写终止原因，退出必须留痕",
                    assertThrows(ServiceException.class, () -> service.terminate(noTerminateReason)).getMessage());
            assertEquals("授权 " + AUTH_NO_1 + " 已终止，历史订单保留留痕", service.terminate(reasonCmd(authId, "合作结束")));
            assertEquals("terminated", authRepo.selectById(authId).getStatus());
            assertEquals("该授权已终止或不存在",
                    assertThrows(ServiceException.class, () -> service.terminate(reasonCmd(authId, "再终一次"))).getMessage());
        }
    }

    @Test
    void 解除暂停_已过期置expired并提示续期() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            PartnerAuthorizationCmd expiredCmd = cmd(P1);
            expiredCmd.setValidFrom(TODAY.minusDays(60).toString());
            expiredCmd.setValidTo(TODAY.minusDays(1).toString());
            Long authId = service.create(expiredCmd);
            service.suspend(reasonCmd(authId, "整顿"));
            assertEquals("已解除暂停，但授权已过期，请走续期流程", service.resume(reasonCmd(authId, null)));
            assertEquals("expired", authRepo.selectById(authId).getStatus());
        }
    }

    // ==================== 渠道订单 ====================

    @Test
    void 渠道下单_入参守卫与拦截文案() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        partnerRepo.seed(P2, ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertEquals("渠道下单信息不能为空",
                    assertThrows(ServiceException.class, () -> service.placeOrder(null)).getMessage());
            PartnerChannelOrderCmd noPartner = orderCmd(P1, "华东", "整机", "10");
            noPartner.setPartnerId(null);
            assertEquals("请先选择下单伙伴", assertThrows(ServiceException.class, () -> service.placeOrder(noPartner)).getMessage());
            PartnerChannelOrderCmd noRegion = orderCmd(P1, " ", "整机", "10");
            assertEquals("请选择下单区域与产品线",
                    assertThrows(ServiceException.class, () -> service.placeOrder(noRegion)).getMessage());
            PartnerChannelOrderCmd zeroAmount = orderCmd(P1, "华东", "整机", "0");
            assertEquals("订单金额必须大于 0",
                    assertThrows(ServiceException.class, () -> service.placeOrder(zeroAmount)).getMessage());
            assertEquals("下单被拦截：无授权：该伙伴未取得任何经销授权",
                    assertThrows(ServiceException.class, () -> service.placeOrder(orderCmd(P2, "华东", "整机", "10"))).getMessage());

            service.create(cmd(P1));
            assertEquals("下单被拦截：越区：「华南」不在授权区域（华东）",
                    assertThrows(ServiceException.class, () -> service.placeOrder(orderCmd(P1, "华南", "整机", "10"))).getMessage());
            assertEquals("下单被拦截：超出授信额度：占用 0 + 本单 150 > 额度 100（万元）",
                    assertThrows(ServiceException.class, () -> service.placeOrder(orderCmd(P1, "华东", "整机", "150"))).getMessage());
        }
    }

    @Test
    void 渠道下单_成功占用_结清释放() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            Long authId = service.create(cmd(P1));
            assertEquals("渠道订单已创建，额度已占用", service.placeOrder(orderCmd(P1, "华东", "整机", "80")));
            FePartnerChannelOrder order = orderRepo.selectByAuthIdAndSettleStatus(authId, "open").get(0);
            assertEquals("CO" + TODAY.format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "001", order.getOrderNo());
            assertEquals(authId, order.getAuthId());
            assertEquals("open", order.getSettleStatus());
            assertEquals(TODAY.toString(), order.getOrderDate());
            // 占用 80 + 本单 30 > 100 ⇒ 拦截
            assertEquals("下单被拦截：超出授信额度：占用 80 + 本单 30 > 额度 100（万元）",
                    assertThrows(ServiceException.class, () -> service.placeOrder(orderCmd(P1, "华东", "整机", "30"))).getMessage());

            PartnerChannelOrderSettleCmd settle = new PartnerChannelOrderSettleCmd();
            settle.setId(order.getId());
            assertEquals("订单 " + order.getOrderNo() + " 已结清，对应额度已释放", service.settleOrder(settle));
            assertEquals("settled", orderRepo.selectById(order.getId()).getSettleStatus());
            assertEquals("只有未结清的订单可以结清",
                    assertThrows(ServiceException.class, () -> service.settleOrder(settle)).getMessage());
            assertEquals("渠道订单 id 不能为空",
                    assertThrows(ServiceException.class, () -> service.settleOrder(new PartnerChannelOrderSettleCmd())).getMessage());
            // 结清释放额度后可再下 100
            assertEquals("渠道订单已创建，额度已占用", service.placeOrder(orderCmd(P1, "华东", "整机", "100")));
        }
    }

    // ==================== 健康结论 ====================

    @Test
    void 健康结论_只输出有异常的授权() {
        partnerRepo.seed(P1, ME, MY_DEPT);
        // 直接 seed 三条授权：健康 / 过期仍生效 / 零额度（create 守卫不允许零额度，故直接落 fake）
        authRepo.insert(seedAuth(P1, "AUTH-X-0001", "active", FROM, TO, "100"));
        authRepo.insert(seedAuth(P1, "AUTH-X-0002", "active", FROM, TODAY.minusDays(1).toString(), "100"));
        authRepo.insert(seedAuth(P1, "AUTH-X-0003", "active", FROM, TO, "0"));
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            List<PartnerAuthHealthDTO> rows = service.health(null);
            assertEquals(2, rows.size(), "健康授权不输出");
            assertEquals("AUTH-X-0002", rows.get(0).getAuthNo());
            assertEquals(List.of("已过有效期仍标「生效中」"), rows.get(0).getIssues());
            assertEquals("AUTH-X-0003", rows.get(1).getAuthNo());
            assertEquals(List.of("授信额度为零或负值"), rows.get(1).getIssues());
        }
        try (MockedStatic<LoginHelper> login = loginAs(OTHER, OTHER_DEPT)) {
            assertTrue(service.health(null).isEmpty(), "mine 档看不到他人伙伴的授权");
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

    private PartnerAuthorizationCmd cmd(Long partnerId) {
        PartnerAuthorizationCmd cmd = new PartnerAuthorizationCmd();
        cmd.setPartnerId(partnerId);
        cmd.setGrade("regional");
        cmd.setRegions(List.of("华东"));
        cmd.setLines(List.of("整机"));
        cmd.setValidFrom(FROM);
        cmd.setValidTo(TO);
        cmd.setCreditLimit(bd("100"));
        return cmd;
    }

    private PartnerAuthRenewalCmd renewalCmd(Long authId) {
        PartnerAuthRenewalCmd cmd = new PartnerAuthRenewalCmd();
        cmd.setAuthId(authId);
        cmd.setNewValidTo(TODAY.plusDays(90).toString());
        cmd.setReason("业务扩张需要延长授权");
        return cmd;
    }

    private PartnerAuthRenewalReviewCmd reviewCmd(Long renewalId, boolean approved, String reviewer, String opinion) {
        PartnerAuthRenewalReviewCmd cmd = new PartnerAuthRenewalReviewCmd();
        cmd.setRenewalId(renewalId);
        cmd.setApproved(approved);
        cmd.setReviewer(reviewer);
        cmd.setOpinion(opinion);
        return cmd;
    }

    private PartnerAuthReasonCmd reasonCmd(Long id, String reason) {
        PartnerAuthReasonCmd cmd = new PartnerAuthReasonCmd();
        cmd.setId(id);
        cmd.setReason(reason);
        return cmd;
    }

    private PartnerChannelOrderCmd orderCmd(Long partnerId, String region, String line, String amount) {
        PartnerChannelOrderCmd cmd = new PartnerChannelOrderCmd();
        cmd.setPartnerId(partnerId);
        cmd.setRegion(region);
        cmd.setLine(line);
        cmd.setAmount(bd(amount));
        return cmd;
    }

    private FePartnerAuthorization seedAuth(Long partnerId, String authNo, String status,
                                            String from, String to, String limit) {
        FePartnerAuthorization a = new FePartnerAuthorization();
        a.setPartnerId(partnerId);
        a.setAuthNo(authNo);
        a.setGrade("regional");
        a.setRegions("[\"华东\"]");
        a.setLines("[\"整机\"]");
        a.setValidFrom(from);
        a.setValidTo(to);
        a.setCreditLimit(bd(limit));
        a.setStatus(status);
        a.setDelFlag("0");
        a.setVersion(1);
        return a;
    }

    // ==================== 内存 fake ====================

    private static final class FakeAuthorizationRepository implements FePartnerAuthorizationRepository {
        private final Map<Long, FePartnerAuthorization> rows = new LinkedHashMap<>();
        private long idSeq = 100L;

        @Override
        public FePartnerAuthorization selectById(Long id) {
            FePartnerAuthorization o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public PageResult<FePartnerAuthorization> selectPage(int pageNum, int pageSize, FePartnerAuthorizationQuery query,
                                                             List<Long> scopePartnerIds) {
            List<FePartnerAuthorization> alive = new ArrayList<>();
            for (FePartnerAuthorization o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (scopePartnerIds != null && !scopePartnerIds.contains(o.getPartnerId())) {
                    continue;
                }
                if (query != null && query.getPartnerId() != null && !query.getPartnerId().equals(o.getPartnerId())) {
                    continue;
                }
                if (query != null && query.getStatus() != null && !query.getStatus().equals(o.getStatus())) {
                    continue;
                }
                if (query != null && query.getGrade() != null && !query.getGrade().equals(o.getGrade())) {
                    continue;
                }
                alive.add(copy(o));
            }
            alive.sort((a, b) -> Long.compare(b.getId(), a.getId()));
            return slice(alive, pageNum, pageSize);
        }

        @Override
        public Long insert(FePartnerAuthorization entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerAuthorization entity) {
            FePartnerAuthorization stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerAuthorization next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            int c = 0;
            for (Long id : ids) {
                FePartnerAuthorization o = rows.get(id);
                if (o != null && !"1".equals(o.getDelFlag())) {
                    o.setDelFlag("1");
                    c++;
                }
            }
            return c;
        }

        @Override
        public List<FePartnerAuthorization> selectByPartnerId(Long partnerId) {
            List<FePartnerAuthorization> out = new ArrayList<>();
            for (FePartnerAuthorization o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && partnerId.equals(o.getPartnerId())) {
                    out.add(copy(o));
                }
            }
            out.sort((a, b) -> Long.compare(b.getId(), a.getId()));
            return out;
        }

        @Override
        public List<FePartnerAuthorization> selectByPartnerIds(List<Long> partnerIds) {
            if (partnerIds != null && partnerIds.isEmpty()) {
                return List.of();
            }
            List<FePartnerAuthorization> out = new ArrayList<>();
            for (FePartnerAuthorization o : rows.values()) {
                if ("1".equals(o.getDelFlag())) {
                    continue;
                }
                if (partnerIds == null || partnerIds.contains(o.getPartnerId())) {
                    out.add(copy(o));
                }
            }
            return out;
        }

        @Override
        public long countAll() {
            return rows.values().stream().filter(o -> !"1".equals(o.getDelFlag())).count();
        }

        private static FePartnerAuthorization copy(FePartnerAuthorization s) {
            FePartnerAuthorization d = new FePartnerAuthorization();
            d.setId(s.getId());
            d.setAuthNo(s.getAuthNo());
            d.setPartnerId(s.getPartnerId());
            d.setGrade(s.getGrade());
            d.setRegions(s.getRegions());
            d.setLines(s.getLines());
            d.setValidFrom(s.getValidFrom());
            d.setValidTo(s.getValidTo());
            d.setCreditLimit(s.getCreditLimit());
            d.setStatus(s.getStatus());
            d.setSuspendReason(s.getSuspendReason());
            d.setTerminateReason(s.getTerminateReason());
            d.setVersion(s.getVersion());
            d.setUpdatedBy(s.getUpdatedBy());
            d.setUpdatedAt(s.getUpdatedAt());
            d.setPartnerName(s.getPartnerName());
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

    private static final class FakeRenewalRepository implements FePartnerAuthRenewalRepository {
        private final Map<Long, FePartnerAuthRenewal> rows = new LinkedHashMap<>();
        private long idSeq = 200L;

        @Override
        public FePartnerAuthRenewal selectById(Long id) {
            FePartnerAuthRenewal o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerAuthRenewal> selectByAuthId(Long authId) {
            List<FePartnerAuthRenewal> out = new ArrayList<>();
            for (FePartnerAuthRenewal o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && authId.equals(o.getAuthId())) {
                    out.add(copy(o));
                }
            }
            out.sort((a, b) -> Long.compare(b.getId(), a.getId()));
            return out;
        }

        @Override
        public long countPendingByAuthId(Long authId) {
            return rows.values().stream()
                    .filter(o -> !"1".equals(o.getDelFlag()) && authId.equals(o.getAuthId()) && "pending".equals(o.getStatus()))
                    .count();
        }

        @Override
        public Long insert(FePartnerAuthRenewal entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerAuthRenewal entity) {
            FePartnerAuthRenewal stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerAuthRenewal next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        private static FePartnerAuthRenewal copy(FePartnerAuthRenewal s) {
            FePartnerAuthRenewal d = new FePartnerAuthRenewal();
            d.setId(s.getId());
            d.setAuthId(s.getAuthId());
            d.setOldValidTo(s.getOldValidTo());
            d.setNewValidTo(s.getNewValidTo());
            d.setReason(s.getReason());
            d.setApplicant(s.getApplicant());
            d.setAppliedAt(s.getAppliedAt());
            d.setStatus(s.getStatus());
            d.setReviewer(s.getReviewer());
            d.setReviewedAt(s.getReviewedAt());
            d.setOpinion(s.getOpinion());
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
        private final Map<Long, FePartnerChannelOrder> rows = new LinkedHashMap<>();
        private long idSeq = 300L;

        @Override
        public FePartnerChannelOrder selectById(Long id) {
            FePartnerChannelOrder o = rows.get(id);
            return o == null || "1".equals(o.getDelFlag()) ? null : copy(o);
        }

        @Override
        public List<FePartnerChannelOrder> selectByAuthIdAndSettleStatus(Long authId, String settleStatus) {
            List<FePartnerChannelOrder> out = new ArrayList<>();
            for (FePartnerChannelOrder o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && authId.equals(o.getAuthId()) && settleStatus.equals(o.getSettleStatus())) {
                    out.add(copy(o));
                }
            }
            return out;
        }

        @Override
        public BigDecimal sumOpenAmountByPartnerId(Long partnerId) {
            BigDecimal sum = BigDecimal.ZERO;
            for (FePartnerChannelOrder o : rows.values()) {
                if (!"1".equals(o.getDelFlag()) && partnerId.equals(o.getPartnerId())
                        && "open".equals(o.getSettleStatus()) && o.getAmount() != null) {
                    sum = sum.add(o.getAmount());
                }
            }
            return sum;
        }

        @Override
        public long countAll() {
            return rows.values().stream().filter(o -> !"1".equals(o.getDelFlag())).count();
        }

        @Override
        public Long insert(FePartnerChannelOrder entity) {
            entity.setId(++idSeq);
            rows.put(entity.getId(), copy(entity));
            return entity.getId();
        }

        @Override
        public int update(FePartnerChannelOrder entity) {
            FePartnerChannelOrder stored = rows.get(entity.getId());
            if (stored == null || "1".equals(stored.getDelFlag()) || !Objects.equals(stored.getVersion(), entity.getVersion())) {
                return 0;
            }
            FePartnerChannelOrder next = copy(entity);
            next.setVersion(entity.getVersion() + 1);
            rows.put(entity.getId(), next);
            return 1;
        }

        private static FePartnerChannelOrder copy(FePartnerChannelOrder s) {
            FePartnerChannelOrder d = new FePartnerChannelOrder();
            d.setId(s.getId());
            d.setOrderNo(s.getOrderNo());
            d.setPartnerId(s.getPartnerId());
            d.setAuthId(s.getAuthId());
            d.setRegion(s.getRegion());
            d.setLine(s.getLine());
            d.setAmount(s.getAmount());
            d.setOrderDate(s.getOrderDate());
            d.setSettleStatus(s.getSettleStatus());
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

    private static final class FakeCreditRepository implements FePartnerCreditRepository {
        private final Map<Long, FePartnerCredit> rows = new LinkedHashMap<>();
        private long idSeq = 400L;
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

    private static final class FakePartnerRepository implements FePartnerRepository {
        private final Map<Long, FePartner> rows = new LinkedHashMap<>();

        void seed(Long id, Long ownerId, Long deptId) {
            seedStatus(id, ownerId, deptId, "qualified");
        }

        void seedStatus(Long id, Long ownerId, Long deptId, String status) {
            FePartner p = new FePartner();
            p.setId(id);
            p.setName("伙伴" + id);
            p.setShortName("简称" + id);
            p.setStatus(status);
            p.setOwnerId(ownerId);
            p.setOwnerName("归属人" + ownerId);
            p.setDeptId(deptId);
            p.setDeptName("部门" + deptId);
            p.setDelFlag("0");
            p.setVersion(1);
            rows.put(id, p);
        }

        @Override
        public FePartner selectById(Long id) {
            FePartner p = rows.get(id);
            return p == null || "1".equals(p.getDelFlag()) ? p == null ? null : null : p;
        }

        @Override
        public List<FePartner> selectByIds(List<Long> ids) {
            if (ids == null || ids.isEmpty()) {
                return List.of();
            }
            List<FePartner> out = new ArrayList<>();
            for (Long id : ids) {
                FePartner p = selectById(id);
                if (p != null) {
                    out.add(p);
                }
            }
            return out;
        }

        @Override
        public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
            List<Long> out = new ArrayList<>();
            for (FePartner p : rows.values()) {
                if ("1".equals(p.getDelFlag())) {
                    continue;
                }
                if (ownerId != null && !ownerId.equals(p.getOwnerId())) {
                    continue;
                }
                if (deptId != null && !deptId.equals(p.getDeptId())) {
                    continue;
                }
                out.add(p.getId());
            }
            return out;
        }

        @Override
        public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public Long insert(FePartner entity) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public int update(FePartner entity) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public int deleteByIds(List<Long> ids) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public long countByCreditCode(String creditCode, Long excludeId) {
            throw new UnsupportedOperationException("本测试未触及");
        }

        @Override
        public List<FePartner> selectByScope(Long ownerId, Long deptId) {
            throw new UnsupportedOperationException("本测试未触及");
        }
    }

    private static <T> PageResult<T> slice(List<T> alive, int pageNum, int pageSize) {
        int from = Math.min((pageNum - 1) * pageSize, alive.size());
        int to = Math.min(from + pageSize, alive.size());
        return PageResult.of(new ArrayList<>(alive.subList(from, to)), alive.size(), pageNum, pageSize);
    }
}

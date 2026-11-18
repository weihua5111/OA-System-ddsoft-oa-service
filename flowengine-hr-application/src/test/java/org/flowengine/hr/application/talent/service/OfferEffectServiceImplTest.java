package org.flowengine.hr.application.talent.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.talent.service.impl.OfferEffectServiceImpl;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import org.flowengine.hr.domain.core.entity.HrTalent;
import org.flowengine.hr.domain.core.repository.HrOnboardingRepository;
import org.flowengine.hr.domain.core.repository.HrTalentFollowRepository;
import org.flowengine.hr.domain.core.repository.HrTalentRepository;
import org.flowengine.hr.domain.talent.entity.HrCandidate;
import org.flowengine.hr.domain.talent.entity.HrJobPosting;
import org.flowengine.hr.domain.talent.entity.HrOffer;
import org.flowengine.hr.domain.talent.entity.HrRecruitDemand;
import org.flowengine.hr.domain.talent.repository.HrCandidateRepository;
import org.flowengine.hr.domain.talent.repository.HrJobPostingRepository;
import org.flowengine.hr.domain.talent.repository.HrOfferRepository;
import org.flowengine.hr.domain.talent.repository.HrRecruitDemandRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B3-T5 OfferEffectService 联动钉死（前端 talent-effects.ts acceptOffer/
 * depositOfferTalent + offer.vue offerAction 同语义）：状态门/过期门/候选人门先于写、幂等短路零写入、
 * 入职投影幂等键 candidateId、effected 复用不回改、人才沉淀 tags/来源/跟进/talentId 回填、留痕薪资掩码。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class OfferEffectServiceImplTest {

    private static final Long OFFER = 1L;
    private static final Long CAND = 10L;
    private static final Long POSTING = 20L;
    private static final Long DEMAND = 50L;
    private static final Long DEPT = 60L;
    private static final Long POST = 30L;
    private static final Long LEVEL = 40L;
    private static final Long OB = 900L;
    private static final Long TALENT = 700L;

    @Mock private HrOfferRepository offerRepository;
    @Mock private HrCandidateRepository candidateRepository;
    @Mock private HrJobPostingRepository jobPostingRepository;
    @Mock private HrRecruitDemandRepository recruitDemandRepository;
    @Mock private HrOnboardingRepository onboardingRepository;
    @Mock private HrTalentRepository talentRepository;
    @Mock private HrTalentFollowRepository talentFollowRepository;
    @Mock private HrChangeLogService changeLogService;

    @InjectMocks private OfferEffectServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn("1001");
        login.when(LoginHelper::getUserId).thenReturn(1001L);
        login.when(LoginHelper::getNickName).thenReturn("人事专员");
        return login;
    }

    private HrOffer offer(String status, LocalDate expire) {
        HrOffer o = new HrOffer();
        o.setId(OFFER);
        o.setCandidateId(CAND);
        o.setPostingId(POSTING);
        o.setPostId(POST);
        o.setLevelId(LEVEL);
        o.setSalary(new BigDecimal("12000"));
        o.setEntryDate(LocalDate.now().plusDays(20));
        o.setExpireDate(expire);
        o.setStatus(status);
        o.setRevision(0);
        return o;
    }

    private HrCandidate candidate(Long talentId) {
        HrCandidate c = new HrCandidate();
        c.setId(CAND);
        c.setName("张三");
        c.setPhone("13800000000");
        c.setTags("[\"高潜\"]");
        c.setTalentId(talentId);
        c.setRevision(0);
        return c;
    }

    private void stubDemandChain() {
        HrJobPosting posting = new HrJobPosting();
        posting.setId(POSTING);
        posting.setDemandId(DEMAND);
        when(jobPostingRepository.selectById(POSTING)).thenReturn(posting);
        HrRecruitDemand demand = new HrRecruitDemand();
        demand.setId(DEMAND);
        demand.setDeptId(DEPT);
        demand.setPostId(POST);
        when(recruitDemandRepository.selectById(DEMAND)).thenReturn(demand);
    }

    private void stubNoOnboarding() {
        when(onboardingRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(), 0, 1, 50));
    }

    @Test
    void accept_sent未过期_生成draft入职单_状态accepted() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffer o = offer("sent", LocalDate.now().plusDays(10));
            when(offerRepository.selectById(OFFER)).thenReturn(o);
            when(candidateRepository.selectById(CAND)).thenReturn(candidate(null));
            stubDemandChain();
            stubNoOnboarding();
            when(offerRepository.updateById(any())).thenReturn(1);
            when(onboardingRepository.insert(any())).thenAnswer(inv -> {
                HrOnboarding ob = inv.getArgument(0);
                ob.setId(OB);
                return OB;
            });

            OfferEffectService.AcceptResult r = service.accept(OFFER);

            assertEquals(String.valueOf(OB), r.onboardingId());
            assertEquals("accepted", o.getStatus());
            ArgumentCaptor<HrOnboarding> cap = ArgumentCaptor.forClass(HrOnboarding.class);
            verify(onboardingRepository).insert(cap.capture());
            HrOnboarding created = cap.getValue();
            assertEquals("draft", created.getApprovalStatus(), "入职单走草稿态，不被 Offer 接受 bypass");
            assertEquals(CAND, created.getCandidateId());
            assertEquals("张三", created.getName());
            assertEquals(DEPT, created.getDeptId(), "部门取职位关联需求真源");
            assertEquals(POST, created.getPostId());
            assertEquals(new BigDecimal("12000"), created.getSalary());
            assertEquals(Integer.valueOf(3), created.getProbationMonths());
            assertNull(created.getProcessInstanceId(), "审批预留恒空");
            // 留痕薪资掩码：Offer接受建档 after 含 **** 不含明文 12000
            ArgumentCaptor<org.flowengine.hr.application.core.cmd.HrChangeLogCmd> logCap =
                    ArgumentCaptor.forClass(org.flowengine.hr.application.core.cmd.HrChangeLogCmd.class);
            verify(changeLogService, org.mockito.Mockito.atLeastOnce()).append(logCap.capture());
            boolean masked = logCap.getAllValues().stream()
                    .filter(l -> "Offer接受建档".equals(l.getField()))
                    .allMatch(l -> l.getAfter().contains("****") && !l.getAfter().contains("12000"));
            org.junit.jupiter.api.Assertions.assertTrue(masked, "入职建档留痕薪资必须掩码（R49）");
        }
    }

    @Test
    void accept_alreadyAccepted_effected入职复用_零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffer o = offer("accepted", LocalDate.now().plusDays(10));
            when(offerRepository.selectById(OFFER)).thenReturn(o);
            when(candidateRepository.selectById(CAND)).thenReturn(candidate(null));
            HrOnboarding effected = new HrOnboarding();
            effected.setId(OB);
            effected.setCandidateId(CAND);
            effected.setApprovalStatus("effected");
            when(onboardingRepository.selectPage(anyInt(), anyInt(), any()))
                    .thenReturn(PageResult.of(List.of(effected), 1, 1, 50));

            OfferEffectService.AcceptResult r = service.accept(OFFER);

            assertEquals(String.valueOf(OB), r.onboardingId());
            verify(offerRepository, never()).updateById(any());
            verify(onboardingRepository, never()).insert(any());
            verify(onboardingRepository, never()).updateById(any());
        }
    }

    @Test
    void accept_sent已过期_自动转expired并沉淀_无入职单() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffer o = offer("sent", LocalDate.now().minusDays(1));
            when(offerRepository.selectById(OFFER)).thenReturn(o);
            when(candidateRepository.selectById(CAND)).thenReturn(candidate(null));
            when(offerRepository.updateById(any())).thenReturn(1);
            when(talentRepository.insert(any())).thenAnswer(inv -> {
                HrTalent t = inv.getArgument(0);
                t.setId(TALENT);
                return TALENT;
            });
            when(candidateRepository.updateById(any())).thenReturn(1);

            OfferEffectService.AcceptResult r = service.accept(OFFER);

            assertNull(r.onboardingId());
            assertEquals("expired", o.getStatus());
            verify(onboardingRepository, never()).insert(any());
            ArgumentCaptor<HrTalent> cap = ArgumentCaptor.forClass(HrTalent.class);
            verify(talentRepository).insert(cap.capture());
            assertEquals("candidate", cap.getValue().getSource());
            assertEquals("[\"高潜\"]", cap.getValue().getTags());
            verify(talentFollowRepository).insert(any());
        }
    }

    @Test
    void accept_非sent状态_拒绝零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(offerRepository.selectById(OFFER)).thenReturn(offer("draft", LocalDate.now().plusDays(10)));
            assertEquals("Offer 状态「draft」不允许接受",
                    assertThrows(ServiceException.class, () -> service.accept(OFFER)).getMessage());
            verify(offerRepository, never()).updateById(any());
            verify(onboardingRepository, never()).insert(any());
        }
    }

    @Test
    void accept_候选人缺失_拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(offerRepository.selectById(OFFER)).thenReturn(offer("sent", LocalDate.now().plusDays(10)));
            when(candidateRepository.selectById(CAND)).thenReturn(null);
            assertEquals("候选人不存在，无法流转 Offer",
                    assertThrows(ServiceException.class, () -> service.accept(OFFER)).getMessage());
            verify(offerRepository, never()).updateById(any());
        }
    }

    @Test
    void accept_sent未过期_既有draft入职_按真源同步预填() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffer o = offer("sent", LocalDate.now().plusDays(10));
            when(offerRepository.selectById(OFFER)).thenReturn(o);
            when(candidateRepository.selectById(CAND)).thenReturn(candidate(null));
            stubDemandChain();
            HrOnboarding draft = new HrOnboarding();
            draft.setId(OB);
            draft.setCandidateId(CAND);
            draft.setApprovalStatus("draft");
            draft.setName("旧名");
            draft.setSalary(new BigDecimal("8000"));
            draft.setRevision(0);
            when(onboardingRepository.selectPage(anyInt(), anyInt(), any()))
                    .thenReturn(PageResult.of(List.of(draft), 1, 1, 50));
            when(offerRepository.updateById(any())).thenReturn(1);
            when(onboardingRepository.updateById(any())).thenReturn(1);

            service.accept(OFFER);

            assertEquals("张三", draft.getName());
            assertEquals(new BigDecimal("12000"), draft.getSalary(), "按 Offer 真源更新预填");
            verify(onboardingRepository).updateById(any());
            verify(onboardingRepository, never()).insert(any());
        }
    }

    @Test
    void deposit_sent拒绝_新建人才并回填talentId() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffer o = offer("sent", LocalDate.now().plusDays(10));
            when(offerRepository.selectById(OFFER)).thenReturn(o);
            HrCandidate c = candidate(null);
            when(candidateRepository.selectById(CAND)).thenReturn(c);
            when(offerRepository.updateById(any())).thenReturn(1);
            when(talentRepository.insert(any())).thenAnswer(inv -> {
                HrTalent t = inv.getArgument(0);
                t.setId(TALENT);
                return TALENT;
            });
            when(candidateRepository.updateById(any())).thenReturn(1);

            service.deposit(OFFER, "rejected");

            assertEquals("rejected", o.getStatus());
            assertEquals(TALENT, c.getTalentId(), "回填 candidate.talentId");
            verify(talentFollowRepository).insert(any());
            verify(candidateRepository).updateById(any());
        }
    }

    @Test
    void deposit_已是目标态_幂等短路零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(offerRepository.selectById(OFFER)).thenReturn(offer("rejected", LocalDate.now().plusDays(10)));
            service.deposit(OFFER, "rejected");
            verify(offerRepository, never()).updateById(any());
            verify(talentRepository, never()).insert(any());
            verify(talentFollowRepository, never()).insert(any());
        }
    }

    @Test
    void deposit_已沉淀_同步姓名tags追加跟进_保留盘点潜力() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffer o = offer("sent", LocalDate.now().plusDays(10));
            when(offerRepository.selectById(OFFER)).thenReturn(o);
            when(candidateRepository.selectById(CAND)).thenReturn(candidate(TALENT));
            HrTalent existing = new HrTalent();
            existing.setId(TALENT);
            existing.setName("旧名");
            existing.setPerformance("A");
            existing.setPotential("高");
            existing.setRevision(0);
            when(talentRepository.selectById(TALENT)).thenReturn(existing);
            when(offerRepository.updateById(any())).thenReturn(1);
            when(talentRepository.updateById(any())).thenReturn(1);

            service.deposit(OFFER, "expired");

            assertEquals("张三", existing.getName());
            assertEquals("[\"高潜\"]", existing.getTags());
            assertEquals("A", existing.getPerformance(), "保留盘点/绩效潜力");
            assertEquals("高", existing.getPotential());
            verify(talentRepository, never()).insert(any());
            // talentId 已回填不重复写候选人
            verify(candidateRepository, never()).updateById(any());
            verify(talentFollowRepository).insert(any());
        }
    }

    @Test
    void deposit_状态不符_拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(offerRepository.selectById(OFFER)).thenReturn(offer("accepted", LocalDate.now().plusDays(10)));
            assertEquals("Offer 状态与沉淀口径不符",
                    assertThrows(ServiceException.class, () -> service.deposit(OFFER, "rejected")).getMessage());
            verify(offerRepository, never()).updateById(any());
        }
    }

    @Test
    void deposit_非法reason_拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            assertEquals("沉淀口径非法，应为 rejected/expired",
                    assertThrows(ServiceException.class, () -> service.deposit(OFFER, "accepted")).getMessage());
        }
    }

    @Test
    void mark_submit_draft转pending() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffer o = offer("draft", LocalDate.now().plusDays(10));
            when(offerRepository.selectById(OFFER)).thenReturn(o);
            when(offerRepository.updateById(any())).thenReturn(1);
            service.mark(OFFER, "submit");
            assertEquals("pending", o.getStatus());
        }
    }

    @Test
    void accept_accepted幂等_预填值未变_零写入不刷留痕() {
        // R1 Minor-3 缺口钉死：updatePrefill changed=false 分支——重复 accept 不写入职单不刷留痕
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffer o = offer("accepted", LocalDate.now().plusDays(10));
            when(offerRepository.selectById(OFFER)).thenReturn(o);
            when(candidateRepository.selectById(CAND)).thenReturn(candidate(null));
            stubDemandChain();
            HrOnboarding draft = new HrOnboarding();
            draft.setId(OB);
            draft.setCandidateId(CAND);
            draft.setApprovalStatus("draft");
            draft.setName("张三");
            draft.setPhone("13800000000");
            draft.setDeptId(DEPT);
            draft.setPostId(POST);
            draft.setLevelId(LEVEL);
            draft.setPlannedEntryDate(o.getEntryDate());
            draft.setSalary(new BigDecimal("12000"));
            draft.setRevision(0);
            when(onboardingRepository.selectPage(anyInt(), anyInt(), any()))
                    .thenReturn(PageResult.of(List.of(draft), 1, 1, 50));

            OfferEffectService.AcceptResult r = service.accept(OFFER);

            assertEquals(String.valueOf(OB), r.onboardingId());
            verify(offerRepository, never()).updateById(any());
            verify(onboardingRepository, never()).updateById(any());
            verify(onboardingRepository, never()).insert(any());
            verify(changeLogService, never()).append(any());
        }
    }

    @Test
    void deposit_悬空talentId_生成新id回填_不复用旧id() {
        // R1 Minor-2：逻辑删除后主键仍占用，同 id insert 必冲突——悬空分支不得预置旧 id
        try (MockedStatic<LoginHelper> ignored = login()) {
            Long dangling = 777L;
            HrOffer o = offer("sent", LocalDate.now().plusDays(10));
            when(offerRepository.selectById(OFFER)).thenReturn(o);
            HrCandidate c = candidate(dangling);
            when(candidateRepository.selectById(CAND)).thenReturn(c);
            when(talentRepository.selectById(dangling)).thenReturn(null);
            when(offerRepository.updateById(any())).thenReturn(1);
            java.util.concurrent.atomic.AtomicReference<Long> idAtInsert = new java.util.concurrent.atomic.AtomicReference<>();
            when(talentRepository.insert(any())).thenAnswer(inv -> {
                HrTalent t = inv.getArgument(0);
                idAtInsert.set(t.getId());
                t.setId(TALENT);
                return TALENT;
            });
            when(candidateRepository.updateById(any())).thenReturn(1);

            service.deposit(OFFER, "rejected");

            assertNull(idAtInsert.get(), "insert 时不得预置悬空旧 id（主键冲突），由仓储生成新 id");
            assertEquals(TALENT, c.getTalentId(), "新 id 回填 candidate.talentId，不保留悬空 777");
            verify(candidateRepository).updateById(any());
            ArgumentCaptor<HrTalent> cap = ArgumentCaptor.forClass(HrTalent.class);
            verify(talentRepository).insert(cap.capture());
            assertEquals("candidate", cap.getValue().getSource());
            verify(talentFollowRepository).insert(any());
        }
    }

    @Test
    void mark_approve_pending转sent() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffer o = offer("pending", LocalDate.now().plusDays(10));
            when(offerRepository.selectById(OFFER)).thenReturn(o);
            when(offerRepository.updateById(any())).thenReturn(1);
            service.mark(OFFER, "approve");
            assertEquals("sent", o.getStatus());
            verify(offerRepository).updateById(any());
        }
    }

    @Test
    void mark_back_pending退回draft() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffer o = offer("pending", LocalDate.now().plusDays(10));
            when(offerRepository.selectById(OFFER)).thenReturn(o);
            when(offerRepository.updateById(any())).thenReturn(1);
            service.mark(OFFER, "back");
            assertEquals("draft", o.getStatus());
            verify(offerRepository).updateById(any());
        }
    }

    @Test
    void mark_accept动作_拒绝走专用端点() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(offerRepository.selectById(OFFER)).thenReturn(offer("sent", LocalDate.now().plusDays(10)));
            assertEquals("Offer 动作非法，应为 submit/approve/back",
                    assertThrows(ServiceException.class, () -> service.mark(OFFER, "accept")).getMessage());
            verify(offerRepository, never()).updateById(any());
        }
    }
}
package org.flowengine.hr.application.talent.service;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.talent.service.impl.OfferEffectServiceImpl;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import org.flowengine.hr.domain.core.entity.HrTalent;
import org.flowengine.hr.domain.core.entity.HrTalentFollow;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B3-T6 OfferEffect 联动补充（补 T5 字段映射/沉淀 reason 缺口）。
 * 既有 OfferEffectServiceImplTest 覆盖状态门/过期门/幂等/部分映射，本类补：
 * accept 入职单 candidate→onboarding 完整字段映射（phone/levelId/plannedEntryDate/employeeNo/checklist）、
 * deposit rejected/expired 两 reason 新建人才跟进文案与留痕 sourceDoc 区分。
 * 改字段映射或沉淀文案/留痕口径本类对应用例必红。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class OfferEffectLinkageSupplementTest {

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

    private HrOffer offer() {
        HrOffer o = new HrOffer();
        o.setId(OFFER);
        o.setCandidateId(CAND);
        o.setPostingId(POSTING);
        o.setPostId(POST);
        o.setLevelId(LEVEL);
        o.setSalary(new BigDecimal("12000"));
        o.setEntryDate(LocalDate.now().plusDays(20));
        o.setExpireDate(LocalDate.now().plusDays(10));
        o.setStatus("sent");
        o.setRevision(0);
        return o;
    }

    private HrCandidate candidate() {
        HrCandidate c = new HrCandidate();
        c.setId(CAND);
        c.setName("张三");
        c.setPhone("13800000000");
        c.setTags("[\"高潜\"]");
        c.setTalentId(null);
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

    @Test
    void accept_sent未过期_入职单candidate到onboarding完整字段映射() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrOffer o = offer();
            when(offerRepository.selectById(OFFER)).thenReturn(o);
            when(candidateRepository.selectById(CAND)).thenReturn(candidate());
            stubDemandChain();
            when(onboardingRepository.selectPage(anyInt(), anyInt(), any()))
                    .thenReturn(PageResult.of(List.of(), 0, 1, 50));
            when(offerRepository.updateById(any())).thenReturn(1);
            when(onboardingRepository.insert(any())).thenAnswer(inv -> {
                HrOnboarding ob = inv.getArgument(0);
                ob.setId(OB);
                return OB;
            });

            service.accept(OFFER);

            ArgumentCaptor<HrOnboarding> cap = ArgumentCaptor.forClass(HrOnboarding.class);
            verify(onboardingRepository).insert(cap.capture());
            HrOnboarding created = cap.getValue();
            assertEquals(CAND, created.getCandidateId());
            assertEquals("张三", created.getName(), "name 取候选人");
            assertEquals("13800000000", created.getPhone(), "phone 取候选人");
            assertEquals(DEPT, created.getDeptId(), "deptId 取职位关联需求真源");
            assertEquals(POST, created.getPostId(), "postId 取 Offer");
            assertEquals(LEVEL, created.getLevelId(), "levelId 取 Offer");
            assertEquals(o.getEntryDate(), created.getPlannedEntryDate(), "plannedEntryDate 取 Offer.entryDate");
            assertEquals(new BigDecimal("12000"), created.getSalary());
            assertEquals("", created.getEmployeeNo(), "工号入职生效时生成，建档恒空串");
            assertEquals(Integer.valueOf(3), created.getProbationMonths());
            assertEquals("[]", created.getAttachments());
            assertEquals("0", created.getDelFlag());
            assertEquals(Integer.valueOf(0), created.getRevision());
            assertTrue(created.getChecklist().contains("IT 账号开通"), "入职清单种子逐字：" + created.getChecklist());
            assertTrue(created.getChecklist().contains("导师指定"));
        }
    }

    @Test
    void deposit_sent拒绝_新建人才_跟进文案与留痕sourceDoc钉死() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(offerRepository.selectById(OFFER)).thenReturn(offer());
            when(candidateRepository.selectById(CAND)).thenReturn(candidate());
            when(offerRepository.updateById(any())).thenReturn(1);
            when(talentRepository.insert(any())).thenAnswer(inv -> {
                HrTalent t = inv.getArgument(0);
                t.setId(TALENT);
                return TALENT;
            });
            when(candidateRepository.updateById(any())).thenReturn(1);

            service.deposit(OFFER, "rejected");

            ArgumentCaptor<HrTalent> talentCap = ArgumentCaptor.forClass(HrTalent.class);
            verify(talentRepository).insert(talentCap.capture());
            assertEquals("candidate", talentCap.getValue().getSource());
            assertEquals("[\"高潜\"]", talentCap.getValue().getTags());
            assertEquals("张三", talentCap.getValue().getName());
            ArgumentCaptor<HrTalentFollow> followCap = ArgumentCaptor.forClass(HrTalentFollow.class);
            verify(talentFollowRepository).insert(followCap.capture());
            assertEquals(TALENT, followCap.getValue().getTalentId());
            assertEquals("Offer 拒绝，沉淀人才库", followCap.getValue().getContent(), "rejected reason 跟进文案");
            ArgumentCaptor<HrChangeLogCmd> logCap = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService, atLeastOnce()).append(logCap.capture());
            List<HrChangeLogCmd> depositLogs = logCap.getAllValues().stream()
                    .filter(l -> "Offer拒绝沉淀".equals(l.getField())).toList();
            assertEquals(1, depositLogs.size());
            assertEquals(String.valueOf(OFFER), depositLogs.get(0).getSourceDoc(), "留痕 sourceDoc=Offer id");
            assertEquals("talent", depositLogs.get(0).getEntity());
            assertEquals(TALENT, depositLogs.get(0).getEntityId());
        }
    }

    @Test
    void deposit_sent过期_新建人才_过期reason跟进文案与留痕区分() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(offerRepository.selectById(OFFER)).thenReturn(offer());
            when(candidateRepository.selectById(CAND)).thenReturn(candidate());
            when(offerRepository.updateById(any())).thenReturn(1);
            when(talentRepository.insert(any())).thenAnswer(inv -> {
                HrTalent t = inv.getArgument(0);
                t.setId(TALENT);
                return TALENT;
            });
            when(candidateRepository.updateById(any())).thenReturn(1);

            service.deposit(OFFER, "expired");

            ArgumentCaptor<HrTalentFollow> followCap = ArgumentCaptor.forClass(HrTalentFollow.class);
            verify(talentFollowRepository).insert(followCap.capture());
            assertEquals("Offer 过期，沉淀人才库", followCap.getValue().getContent(), "expired reason 跟进文案");
            ArgumentCaptor<HrChangeLogCmd> logCap = ArgumentCaptor.forClass(HrChangeLogCmd.class);
            verify(changeLogService, atLeastOnce()).append(logCap.capture());
            assertTrue(logCap.getAllValues().stream().anyMatch(l -> "Offer过期沉淀".equals(l.getField())),
                    "expired 留痕 field 与 rejected 区分");
            assertFalse(logCap.getAllValues().stream().anyMatch(l -> "Offer拒绝沉淀".equals(l.getField())),
                    "expired 不得写拒绝沉淀留痕");
        }
    }
}
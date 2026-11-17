package org.flowengine.hr.application.talent.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.application.talent.cmd.HrJobPostingCmd;
import org.flowengine.hr.application.talent.cmd.HrOfferCmd;
import org.flowengine.hr.application.talent.service.impl.HrJobPostingApplicationServiceImpl;
import org.flowengine.hr.application.talent.service.impl.HrOfferApplicationServiceImpl;
import org.flowengine.hr.application.talent.vo.HrOfferVo;
import org.flowengine.hr.domain.core.entity.HrJobLevel;
import org.flowengine.hr.domain.core.repository.HrJobLevelRepository;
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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B3-T5 薪资入参编辑权门 + 出参掩码服务层钉死（R49）：
 * 携带薪资且无 SALARY_VIEW → 拒「无薪资查看权限，不可编辑薪资」零写入；detail 出参掩码。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class HrSalaryEditGuardTest {

    @Mock private HrOfferRepository offerRepository;
    @Mock private HrCandidateRepository candidateRepository;
    @Mock private HrJobPostingRepository jobPostingRepository;
    @Mock private HrRecruitDemandRepository recruitDemandRepository;
    @Mock private HrJobLevelRepository jobLevelRepository;
    @Mock private HrPermissionGate permissionGate;

    private HrOfferApplicationServiceImpl offerService;

    // jobPosting 服务独立 mock 组（避免与 offer 共享 repository 语义混淆）
    @Mock private HrJobPostingRepository postingRepository;
    @Mock private HrRecruitDemandRepository postingDemandRepository;
    @Mock private org.flowengine.hr.domain.talent.repository.HrInterviewRepository interviewRepository;
    @Mock private HrOfferRepository postingOfferRepository;
    @Mock private HrPermissionGate postingGate;

    @org.junit.jupiter.api.BeforeEach
    void init() {
        offerService = new HrOfferApplicationServiceImpl(offerRepository, candidateRepository,
                jobPostingRepository, recruitDemandRepository, jobLevelRepository, permissionGate);
    }

    private HrJobPostingApplicationServiceImpl postingService() {
        return new HrJobPostingApplicationServiceImpl(postingRepository, postingDemandRepository,
                interviewRepository, postingOfferRepository, postingGate);
    }

    private void stubOfferChain() {
        when(candidateRepository.selectById(10L)).thenReturn(new HrCandidate());
        HrJobPosting posting = new HrJobPosting();
        posting.setDemandId(50L);
        when(jobPostingRepository.selectById(20L)).thenReturn(posting);
        HrRecruitDemand demand = new HrRecruitDemand();
        demand.setPostId(30L);
        when(recruitDemandRepository.selectById(50L)).thenReturn(demand);
        when(jobLevelRepository.selectById(40L)).thenReturn(new HrJobLevel());
    }

    private HrOfferCmd offerCmd() {
        HrOfferCmd cmd = new HrOfferCmd();
        cmd.setCandidateId(10L);
        cmd.setPostingId(20L);
        cmd.setLevelId(40L);
        cmd.setSalary(new BigDecimal("12000"));
        cmd.setEntryDate("2026-12-01");
        cmd.setExpireDate("2026-11-30");
        return cmd;
    }

    @Test
    void offer_create携带薪资无权限_拒绝零写入() {
        stubOfferChain();
        when(permissionGate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(false);
        assertEquals("无薪资查看权限，不可编辑薪资",
                assertThrows(ServiceException.class, () -> offerService.create(offerCmd())).getMessage());
        verify(offerRepository, never()).insert(any());
    }

    @Test
    void offer_create携带薪资有权限_放行() {
        stubOfferChain();
        when(permissionGate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(true);
        when(offerRepository.insert(any())).thenReturn(1L);
        assertEquals(1L, offerService.create(offerCmd()));
    }

    @Test
    void offer_detail无权限_薪资掩码() {
        HrOffer o = new HrOffer();
        o.setId(1L);
        o.setSalary(new BigDecimal("12000"));
        o.setStatus("sent");
        when(offerRepository.selectById(1L)).thenReturn(o);
        when(permissionGate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(false);
        HrOfferVo vo = offerService.detail(1L);
        assertNull(vo.getSalary());
    }

    @Test
    void posting_update携带薪资无权限_拒绝零写入() {
        HrJobPosting exist = new HrJobPosting();
        exist.setId(20L);
        exist.setStatus("open");
        exist.setSalaryMin(new BigDecimal("8000"));
        exist.setSalaryMax(new BigDecimal("15000"));
        exist.setRevision(0);
        when(postingRepository.selectById(20L)).thenReturn(exist);
        when(postingGate.has(HrPermissionGate.SALARY_VIEW)).thenReturn(false);

        HrJobPostingCmd cmd = new HrJobPostingCmd();
        cmd.setId(20L);
        cmd.setRevision(0);
        cmd.setSalaryMin(new BigDecimal("9000"));

        assertEquals("无薪资查看权限，不可编辑薪资",
                assertThrows(ServiceException.class, () -> postingService().update(cmd)).getMessage());
        verify(postingRepository, never()).updateById(any());
    }

    @Test
    void posting_update不带薪资_沿用现值无需权限() {
        HrJobPosting exist = new HrJobPosting();
        exist.setId(20L);
        exist.setStatus("open");
        exist.setTitle("工程师");
        exist.setSalaryMin(new BigDecimal("8000"));
        exist.setSalaryMax(new BigDecimal("15000"));
        exist.setRevision(0);
        when(postingRepository.selectById(20L)).thenReturn(exist);
        when(postingRepository.updateById(any())).thenReturn(1);

        HrJobPostingCmd cmd = new HrJobPostingCmd();
        cmd.setId(20L);
        cmd.setRevision(0);
        cmd.setLocation("北京");

        postingService().update(cmd);
        // 不带薪资不触编辑权门，沿用现值
        assertEquals(new BigDecimal("8000"), exist.getSalaryMin());
        verify(postingRepository).updateById(any());
    }
}
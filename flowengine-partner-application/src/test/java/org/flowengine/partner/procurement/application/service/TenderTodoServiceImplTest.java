package org.flowengine.partner.procurement.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import org.flowengine.partner.procurement.application.service.impl.TenderTodoServiceImpl;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderNotice;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderAwardRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderNoticeRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 待办计数契约口径测试（契约 06 卷 §6.9）。
 * 20261117-chenweihua：钉住 buyer/agent 四源合计、supervisor 异议+审计、expert/judge 未出报告、其他角色 0。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class TenderTodoServiceImplTest {

    private final FeTenderNoticeRepository noticeRepo = mock(FeTenderNoticeRepository.class);
    private final FeTenderRegistrationRepository registrationRepo = mock(FeTenderRegistrationRepository.class);
    private final FeTenderEvaluationRepository evaluationRepo = mock(FeTenderEvaluationRepository.class);
    private final FeTenderAwardRepository awardRepo = mock(FeTenderAwardRepository.class);
    private final FeTenderAuditRepository auditRepo = mock(FeTenderAuditRepository.class);
    private final TenderTodoServiceImpl service =
            new TenderTodoServiceImpl(noticeRepo, registrationRepo, evaluationRepo, awardRepo, auditRepo);

    @Test
    void 采购方与代理_四源合计() {
        when(noticeRepo.selectAll()).thenReturn(List.of(notice("draft"), notice("published")));
        when(registrationRepo.selectAll()).thenReturn(List.of(
                reg("applied"), reg("qualifying"), reg("qualified"), reg("rejected")));
        when(evaluationRepo.selectAll()).thenReturn(List.of(
                eval("committee_formed"), eval("reviewing"), eval("scored"), eval("reported")));
        when(awardRepo.selectAll()).thenReturn(List.of(award("approving"), award("objected"), award("archived")));
        // 草稿公告 1 + 待审报名 2 + 未完成评标 2 + 待审批定标 1 = 6
        assertEquals(6, service.count("buyer"));
        assertEquals(6, service.count("agent"));
    }

    @Test
    void 监督_异议加审计全量() {
        when(awardRepo.selectAll()).thenReturn(List.of(award("objected"), award("approving")));
        when(auditRepo.selectAll()).thenReturn(List.of(new FeTenderAudit(), new FeTenderAudit()));
        assertEquals(3, service.count("supervisor"));
        verifyNoInteractions(noticeRepo, registrationRepo, evaluationRepo);
    }

    @Test
    void 专家与评委_未出报告评标() {
        when(evaluationRepo.selectAll()).thenReturn(List.of(
                eval("committee_formed"), eval("reviewing"), eval("scored"), eval("reported")));
        assertEquals(3, service.count("expert"));
        assertEquals(3, service.count("judge"));
        verifyNoInteractions(noticeRepo, registrationRepo, awardRepo, auditRepo);
    }

    @Test
    void 其他角色_零且不查库() {
        assertEquals(0, service.count("guest"));
        assertEquals(0, service.count("supplier"));
        assertEquals(0, service.count("unknown"));
        assertEquals(0, service.count(null));
        verifyNoInteractions(noticeRepo, registrationRepo, evaluationRepo, awardRepo, auditRepo);
    }

    private static FeTenderNotice notice(String status) {
        return new FeTenderNotice().setStatus(status);
    }

    private static FeTenderRegistration reg(String status) {
        return new FeTenderRegistration().setStatus(status);
    }

    private static FeTenderEvaluation eval(String status) {
        return new FeTenderEvaluation().setStatus(status);
    }

    private static FeTenderAward award(String status) {
        return new FeTenderAward().setStatus(status);
    }
}

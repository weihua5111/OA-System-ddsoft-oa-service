package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.partner.procurement.application.service.TenderTodoService;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.entity.FeTenderNotice;
import org.flowengine.partner.procurement.domain.entity.FeTenderRegistration;
import org.flowengine.partner.procurement.domain.enums.TenderAwardStatusEnum;
import org.flowengine.partner.procurement.domain.enums.TenderEvaluationStatusEnum;
import org.flowengine.partner.procurement.domain.enums.TenderPortalRoleEnum;
import org.flowengine.partner.procurement.domain.enums.TenderRegistrationStatusEnum;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderAwardRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderEvaluationRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderNoticeRepository;
import org.flowengine.partner.procurement.domain.repository.FeTenderRegistrationRepository;
import org.springframework.stereotype.Service;

/**
 * 待办计数实现（契约 06 §6.9）。全量内存计数（零裸 SQL）。
 */
@Service("tenderTodoService")
@RequiredArgsConstructor
public class TenderTodoServiceImpl implements TenderTodoService {

    private final FeTenderNoticeRepository noticeRepository;
    private final FeTenderRegistrationRepository registrationRepository;
    private final FeTenderEvaluationRepository evaluationRepository;
    private final FeTenderAwardRepository awardRepository;
    private final FeTenderAuditRepository auditRepository;

    @Override
    public int count(String role) {
        String r = role == null ? "" : role;
        if (TenderPortalRoleEnum.BUYER.getCode().equals(r) || TenderPortalRoleEnum.AGENT.getCode().equals(r)) {
            int n = 0;
            for (FeTenderNotice notice : noticeRepository.selectAll()) {
                if ("draft".equals(notice.getStatus())) {
                    n++;
                }
            }
            for (FeTenderRegistration reg : registrationRepository.selectAll()) {
                if (TenderRegistrationStatusEnum.APPLIED.getCode().equals(reg.getStatus())
                    || TenderRegistrationStatusEnum.QUALIFYING.getCode().equals(reg.getStatus())) {
                    n++;
                }
            }
            for (FeTenderEvaluation eval : evaluationRepository.selectAll()) {
                if (TenderEvaluationStatusEnum.isUnfinished(eval.getStatus())) {
                    n++;
                }
            }
            for (FeTenderAward award : awardRepository.selectAll()) {
                if (TenderAwardStatusEnum.APPROVING.getCode().equals(award.getStatus())) {
                    n++;
                }
            }
            return n;
        }
        if (TenderPortalRoleEnum.SUPERVISOR.getCode().equals(r)) {
            int n = 0;
            for (FeTenderAward award : awardRepository.selectAll()) {
                if (TenderAwardStatusEnum.OBJECTED.getCode().equals(award.getStatus())) {
                    n++;
                }
            }
            return n + auditRepository.selectAll().size();
        }
        if (TenderPortalRoleEnum.EXPERT.getCode().equals(r) || TenderPortalRoleEnum.JUDGE.getCode().equals(r)) {
            int n = 0;
            for (FeTenderEvaluation eval : evaluationRepository.selectAll()) {
                if (!TenderEvaluationStatusEnum.REPORTED.getCode().equals(eval.getStatus())) {
                    n++;
                }
            }
            return n;
        }
        return 0;
    }
}

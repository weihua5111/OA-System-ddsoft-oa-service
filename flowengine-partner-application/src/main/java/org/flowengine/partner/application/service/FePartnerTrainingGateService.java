package org.flowengine.partner.application.service;

import org.flowengine.partner.application.dto.PartnerTrainingGateRowDTO;
import org.flowengine.partner.application.dto.PartnerTrainingMetricsDTO;

import java.util.List;

/**
 * 培训闸门与指标应用服务（契约 05 卷 §5.5：闸门判定在后端 complianceApplies/complianceRiskPartners）。
 * 20261116-chenweihua：gateRows 认证门禁总表（每证一行）；metrics 培训域指标卡。
 * 复用门户报名/课程 + 生态认证，阈值只在 TrainingCalc。
 */
public interface FePartnerTrainingGateService {

    /** 认证门禁总表：所有持有生态认证的伙伴（每证一行） */
    List<PartnerTrainingGateRowDTO> gateRows();

    /** 培训域指标卡 */
    PartnerTrainingMetricsDTO metrics();
}
package org.flowengine.partner.procurement.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 出具评标报告入参（契约 06 卷 §6.5.2 POST /partner/procurement/evaluation/report）。
 * 20261117-chenweihua：evaluationId 评标主键；所有评委完成打分后才允许。
 */
@Data
@Accessors(chain = true)
public class TenderEvaluationReportCmd {
    private Long evaluationId;
}
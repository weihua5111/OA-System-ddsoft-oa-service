package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderEvaluationReportCmd;
import org.flowengine.partner.procurement.application.cmd.TenderEvaluationScoreCmd;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.model.TenderEvalScore;
import org.flowengine.partner.procurement.domain.query.FeTenderEvaluationQuery;

/**
 * 评标应用服务（契约 06 卷 §6.5.1 读 + §6.5.2 评审打分/出具报告）。
 * 20261117-chenweihua：打分按权重算总分 + 偏离度 upsert；报告须全员完成打分。
 */
public interface FeTenderEvaluationService {

    PageResult<FeTenderEvaluation> pageEvaluation(int pageNum, int pageSize, FeTenderEvaluationQuery query);

    TenderEvalScore score(TenderEvaluationScoreCmd cmd);

    FeTenderEvaluation report(TenderEvaluationReportCmd cmd);
}
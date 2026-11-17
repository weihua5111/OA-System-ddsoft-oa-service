package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderEvaluationReportCmd;
import org.flowengine.partner.procurement.application.cmd.TenderEvaluationScoreCmd;
import org.flowengine.partner.procurement.application.service.FeTenderEvaluationService;
import org.flowengine.partner.procurement.domain.entity.FeTenderEvaluation;
import org.flowengine.partner.procurement.domain.model.TenderEvalScore;
import org.flowengine.partner.procurement.domain.query.FeTenderEvaluationQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 评标接口（契约 06 卷 §6.5.1 读 + §6.5.2 评审打分/出具报告）。
 *
 * <p>20261117-chenweihua：打分出参 R&lt;EvalScore&gt;、报告出参 R&lt;Evaluation&gt;，成功文案经 R.okMsg 原样回传。
 * 权限段 partner:procurement:evaluation:list/edit（菜单迁移 60 补）。</p>
 */
@Slf4j
@RestController("tenderEvaluationController")
@RequestMapping("/partner/procurement/evaluation")
@RequiredArgsConstructor
public class FeTenderEvaluationController {

    private final FeTenderEvaluationService evaluationService;

    @SaCheckPermission("partner:procurement:evaluation:list")
    @GetMapping("/list")
    public TableDataInfo<FeTenderEvaluation> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  FeTenderEvaluationQuery query) {
        PageResult<FeTenderEvaluation> result = evaluationService.pageEvaluation(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:procurement:evaluation:edit")
    @PostMapping("/score")
    public R<TenderEvalScore> score(@RequestBody(required = false) TenderEvaluationScoreCmd cmd) {
        return R.okMsg("评分已提交", evaluationService.score(cmd));
    }

    @SaCheckPermission("partner:procurement:evaluation:edit")
    @PostMapping("/report")
    public R<FeTenderEvaluation> report(@RequestBody(required = false) TenderEvaluationReportCmd cmd) {
        return R.okMsg("评标报告已出具", evaluationService.report(cmd));
    }
}
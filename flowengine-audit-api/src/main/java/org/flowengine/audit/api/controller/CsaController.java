package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.CsaLaunchCmd;
import org.flowengine.audit.application.dto.CsaQuestionCmd;
import org.flowengine.audit.application.dto.CsaReviewCmd;
import org.flowengine.audit.application.dto.CsaSchemeCmd;
import org.flowengine.audit.application.dto.CsaSchemeDetail;
import org.flowengine.audit.application.dto.CsaSubmitCmd;
import org.flowengine.audit.application.service.CsaAppService;
import org.flowengine.audit.domain.model.entity.CsaItem;
import org.flowengine.audit.domain.model.entity.CsaQuestion;
import org.flowengine.audit.domain.model.entity.CsaResponse;
import org.flowengine.audit.domain.model.entity.CsaScheme;
import org.flowengine.audit.domain.model.entity.CsaTask;
import org.flowengine.audit.domain.model.query.CsaSchemeQuery;
import org.flowengine.audit.domain.model.query.CsaTaskQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.stat.CsaSummary;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 内控自评价（CSA）接口。
 */
@RestController
@RequestMapping("/audit/v1/csa")
@RequiredArgsConstructor
public class CsaController {

    private final CsaAppService csaAppService;

    // ==================== 方案 ====================

    @SaCheckPermission("audit:csa:query")
    @GetMapping("/scheme/page")
    public R<PageData<CsaScheme>> schemePage(CsaSchemeQuery query) {
        return R.ok(csaAppService.pageScheme(query));
    }

    @SaCheckPermission("audit:csa:query")
    @GetMapping("/scheme/{id}")
    public R<CsaSchemeDetail> schemeDetail(@PathVariable String id) {
        return R.ok(csaAppService.schemeDetail(id));
    }

    @SaCheckPermission("audit:csa:add")
    @PostMapping("/scheme/create")
    public R<CsaScheme> createScheme(@RequestBody CsaSchemeCmd cmd) {
        return R.ok(csaAppService.createScheme(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:csa:edit")
    @PostMapping("/scheme/{id}/update")
    public R<Void> updateScheme(@PathVariable String id, @RequestBody CsaSchemeCmd cmd) {
        csaAppService.updateScheme(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:csa:edit")
    @PostMapping("/scheme/{id}/status")
    public R<Void> changeStatus(@PathVariable String id, @RequestBody Map<String, String> body) {
        csaAppService.changeSchemeStatus(id, body.get("status"), AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:csa:submit")
    @PostMapping("/scheme/{id}/launch")
    public R<Map<String, Object>> launch(@PathVariable String id, @RequestBody CsaLaunchCmd cmd) {
        int count = csaAppService.launch(id, cmd.targets(), AuditOperator.name());
        return R.ok(Map.of("generated", count));
    }

    // ==================== 题目 ====================

    @SaCheckPermission("audit:csa:query")
    @GetMapping("/scheme/{id}/question/list")
    public R<List<CsaQuestion>> questionList(@PathVariable String id) {
        return R.ok(csaAppService.listQuestions(id));
    }

    @SaCheckPermission("audit:csa:edit")
    @PostMapping("/scheme/{id}/question/save")
    public R<CsaQuestion> saveQuestion(@PathVariable String id, @RequestBody CsaQuestionCmd cmd) {
        return R.ok(csaAppService.saveQuestion(id, cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:csa:remove")
    @DeleteMapping("/question/{qid}")
    public R<Void> deleteQuestion(@PathVariable String qid) {
        csaAppService.deleteQuestion(qid, AuditOperator.name());
        return R.ok();
    }

    // ==================== 任务 ====================

    @SaCheckPermission("audit:csa:query")
    @GetMapping("/task/page")
    public R<PageData<CsaTask>> taskPage(CsaTaskQuery query) {
        return R.ok(csaAppService.pageTask(query));
    }

    @SaCheckPermission("audit:csa:query")
    @GetMapping("/task/{id}")
    public R<CsaTask> taskDetail(@PathVariable String id) {
        return R.ok(csaAppService.taskDetail(id));
    }

    @SaCheckPermission("audit:csa:query")
    @GetMapping("/task/{id}/response/list")
    public R<List<CsaResponse>> responseList(@PathVariable String id) {
        return R.ok(csaAppService.listResponses(id));
    }

    @SaCheckPermission("audit:csa:edit")
    @PostMapping("/task/{id}/draft")
    public R<CsaTask> draft(@PathVariable String id, @RequestBody CsaSubmitCmd cmd) {
        return R.ok(csaAppService.draftTask(id, cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:csa:submit")
    @PostMapping("/task/{id}/submit")
    public R<CsaTask> submit(@PathVariable String id, @RequestBody CsaSubmitCmd cmd) {
        return R.ok(csaAppService.submitTask(id, cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:csa:review")
    @PostMapping("/task/{id}/review")
    public R<CsaTask> review(@PathVariable String id, @RequestBody CsaReviewCmd cmd) {
        return R.ok(csaAppService.reviewTask(id, cmd, AuditOperator.name()));
    }

    // ==================== 汇总 / 候选 ====================

    @SaCheckPermission("audit:csa:query")
    @GetMapping("/summary")
    public R<CsaSummary> summary(@RequestParam String schemeId) {
        return R.ok(csaAppService.summary(schemeId));
    }

    @SaCheckPermission("audit:csa:query")
    @GetMapping("/issue/candidates")
    public R<List<CsaItem>> issueCandidates() {
        return R.ok(csaAppService.issueCandidates());
    }
}

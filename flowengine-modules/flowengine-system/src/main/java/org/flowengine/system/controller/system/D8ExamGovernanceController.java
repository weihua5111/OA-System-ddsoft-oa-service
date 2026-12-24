package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD8ExamGovernance;
import org.flowengine.system.service.D8ExamActionPort;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** D8 考试治理 API：AI 辅助阅卷、人工复核发布与防作弊标记。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d8/exam")
public class D8ExamGovernanceController {

    private final D8ExamActionPort port;

    @SaCheckPermission("exam:manage:query")
    @GetMapping("/list")
    public R<List<SysD8ExamGovernance>> list(@RequestParam(required = false) Long examId,
                                             @RequestParam(required = false) String status) {
        return R.ok(port.query(examId, status));
    }

    @SaCheckPermission("exam:take:answer")
    @PostMapping("/ai-grade")
    public R<Map<String, Object>> aiGrade(@RequestBody Map<String, Object> body) {
        return R.ok(port.aiGrade(num(body.get("examId")), num(body.get("answerSheetId")),
                decimal(body.get("aiScore")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("exam:manage:edit")
    @PostMapping("/review")
    public R<Map<String, Object>> review(@RequestBody Map<String, Object> body) {
        return R.ok(port.reviewScore(num(body.get("examId")), num(body.get("answerSheetId")),
                decimal(body.get("humanScore")), Boolean.TRUE.equals(body.get("publish")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("exam:manage:edit")
    @PostMapping("/cheat-flag")
    public R<Map<String, Object>> cheatFlag(@RequestBody Map<String, Object> body) {
        return R.ok(port.flagCheat(num(body.get("examId")), num(body.get("answerSheetId")),
                str(body.get("reason")), str(body.get("requestKey"))));
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long num(Object value) {
        return value == null ? null : Long.valueOf(String.valueOf(value));
    }

    private BigDecimal decimal(Object value) {
        return value == null ? null : new BigDecimal(String.valueOf(value));
    }
}

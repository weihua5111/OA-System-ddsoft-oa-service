package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.SysD8QaGovernance;
import org.flowengine.system.service.D8QaActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** D8 问答治理 API：AI 回答草稿、重复检测、采纳与悬赏结算。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d8/qa")
public class D8QaGovernanceController {

    private final D8QaActionPort port;

    @SaCheckPermission("answer:question:list")
    @GetMapping("/list")
    public R<List<SysD8QaGovernance>> list(@RequestParam(required = false) Long questionId,
                                           @RequestParam(required = false) String status) {
        return R.ok(port.query(questionId, status));
    }

    @SaCheckPermission("answer:answer:publish")
    @PostMapping("/draft")
    public R<Map<String, Object>> draft(@RequestBody Map<String, Object> body) {
        return R.ok(port.draft(num(body.get("questionId")), str(body.get("content")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("answer:admin:edit")
    @PostMapping("/adopt")
    public R<Map<String, Object>> adopt(@RequestBody Map<String, Object> body) {
        return R.ok(port.adopt(num(body.get("questionId")), num(body.get("answerId")),
                intVal(body.get("bountyPoints")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("answer:question:list")
    @PostMapping("/duplicate-check")
    public R<Map<String, Object>> duplicate(@RequestBody Map<String, Object> body) {
        return R.ok(port.duplicateCheck(num(body.get("questionId")), str(body.get("content"))));
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Long num(Object value) {
        return value == null ? null : Long.valueOf(String.valueOf(value));
    }

    private int intVal(Object value) {
        return value == null ? 0 : Integer.parseInt(String.valueOf(value));
    }
}

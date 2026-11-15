package org.flowengine.exam.api;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.exam.application.ExamActionService;
import org.flowengine.exam.application.ExamCrudService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 考试管理系统 REST 接口（契约见 oa-web/docs/20261115-考试管理系统-后端契约文档-P0.md）。
 * <p>
 * 通用 CRUD：/exam/{resource}/list|{id} + POST/PUT/DELETE；13 资源由 ExamCrudService 按名分派。
 * 动作端点：入场/答题/标记/违规/交卷/考试发布/状态流转/成绩发布/申诉/统计/批改。
 * ID 一律 String 接收再解析（雪花 ID 精度安全）。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/exam")
@SaCheckLogin
public class ExamController {

    private final ExamCrudService crudService;
    private final ExamActionService actionService;

    // ===================== 通用 CRUD =====================

    @SaCheckPermission("exam:manage:query")
    @GetMapping("/{resource}/list")
    public R<Map<String, Object>> list(@PathVariable String resource, @RequestParam Map<String, String> filters) {
        filters.remove("resource");
        int pageNum = parsePage(filters.remove("pageNum"), 1);
        int pageSize = parsePage(filters.remove("pageSize"), 500);
        return R.ok(crudService.page(resource, filters, pageNum, pageSize));
    }

    private static int parsePage(String raw, int fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @SaCheckPermission("exam:manage:query")
    @GetMapping("/{resource}/{id}")
    public R<Map<String, Object>> getInfo(@PathVariable String resource, @PathVariable String id) {
        Long longId = ExamIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(crudService.getById(resource, longId));
    }

    @SaCheckPermission("exam:manage:add")
    @PostMapping("/{resource}")
    public R<Map<String, Object>> add(@PathVariable String resource, @RequestBody Map<String, Object> dto) {
        return R.ok(crudService.create(resource, dto));
    }

    @SaCheckPermission("exam:manage:edit")
    @PutMapping("/{resource}")
    public R<Map<String, Object>> edit(@PathVariable String resource, @RequestBody Map<String, Object> dto) {
        return R.ok(crudService.update(resource, dto));
    }

    @SaCheckPermission("exam:manage:remove")
    @DeleteMapping("/{resource}/{ids}")
    public R<Void> remove(@PathVariable String resource, @PathVariable String ids) {
        List<Long> idList = ExamIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的记录");
        }
        crudService.deleteByIds(resource, idList);
        return R.ok();
    }

    // ===================== 考生端动作 =====================

    @SaCheckPermission("exam:take:answer")
    @PostMapping("/session/enter")
    public R<Map<String, Object>> enter(@RequestBody Map<String, Object> body) {
        Long examId = ExamIds.parse(String.valueOf(body.get("examId")));
        Long candidateId = ExamIds.parse(String.valueOf(body.get("candidateId")));
        if (examId == null || candidateId == null) {
            return R.fail("examId/candidateId 格式错误");
        }
        return R.ok(actionService.enter(examId, candidateId));
    }

    @SaCheckPermission("exam:take:answer")
    @PostMapping("/session/{id}/answer")
    public R<Void> answer(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Long sessionId = ExamIds.parse(id);
        if (sessionId == null) {
            return R.fail("会话ID格式错误");
        }
        String questionId = String.valueOf(body.get("questionId"));
        actionService.saveAnswer(sessionId, questionId, body.get("answer"));
        return R.ok();
    }

    @SaCheckPermission("exam:take:answer")
    @PostMapping("/session/{id}/mark")
    public R<Void> mark(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Long sessionId = ExamIds.parse(id);
        if (sessionId == null) {
            return R.fail("会话ID格式错误");
        }
        actionService.toggleMark(sessionId, String.valueOf(body.get("questionId")));
        return R.ok();
    }

    @SaCheckPermission("exam:take:answer")
    @PostMapping("/session/{id}/violation")
    public R<Map<String, Object>> violation(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Long sessionId = ExamIds.parse(id);
        if (sessionId == null) {
            return R.fail("会话ID格式错误");
        }
        return R.ok(actionService.violation(sessionId, String.valueOf(body.get("type"))));
    }

    @SaCheckPermission("exam:take:answer")
    @PostMapping("/session/{id}/submit")
    public R<Map<String, Object>> submit(@PathVariable String id, @RequestBody(required = false) Map<String, Object> body) {
        Long sessionId = ExamIds.parse(id);
        if (sessionId == null) {
            return R.fail("会话ID格式错误");
        }
        boolean forced = body != null && Boolean.TRUE.equals(body.get("forced"));
        return R.ok(actionService.submit(sessionId, forced));
    }

    // ===================== 考试管理动作 =====================

    @SaCheckPermission("exam:manage:edit")
    @PostMapping("/exam/{id}/publish")
    public R<Map<String, Object>> publishExam(@PathVariable String id) {
        Long examId = ExamIds.parse(id);
        if (examId == null) {
            return R.fail("考试ID格式错误");
        }
        return R.ok(actionService.publishExam(examId));
    }

    @SaCheckPermission("exam:manage:edit")
    @PostMapping("/exam/{id}/transition")
    public R<Map<String, Object>> transition(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Long examId = ExamIds.parse(id);
        if (examId == null) {
            return R.fail("考试ID格式错误");
        }
        return R.ok(actionService.transition(examId, String.valueOf(body.get("to"))));
    }

    // ===================== 成绩动作 =====================

    @SaCheckPermission("exam:manage:edit")
    @PostMapping("/score/publish")
    public R<Map<String, Object>> publishScores(@RequestBody Map<String, Object> body) {
        Long examId = ExamIds.parse(String.valueOf(body.get("examId")));
        if (examId == null) {
            return R.fail("examId 格式错误");
        }
        List<Long> ids = new java.util.ArrayList<>();
        if (body.get("ids") instanceof List<?> raw) {
            for (Object o : raw) {
                Long v = ExamIds.parse(String.valueOf(o));
                if (v != null) {
                    ids.add(v);
                }
            }
        }
        return R.ok(actionService.publishScores(examId, ids));
    }

    @SaCheckPermission("exam:take:answer")
    @PostMapping("/score/{id}/appeal")
    public R<Map<String, Object>> appealSubmit(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Long scoreId = ExamIds.parse(id);
        if (scoreId == null) {
            return R.fail("成绩ID格式错误");
        }
        return R.ok(actionService.appealSubmit(scoreId, String.valueOf(body.get("reason"))));
    }

    @SaCheckPermission("exam:manage:edit")
    @PostMapping("/score/{id}/appeal/review")
    public R<Map<String, Object>> appealReview(@PathVariable String id) {
        Long scoreId = ExamIds.parse(id);
        if (scoreId == null) {
            return R.fail("成绩ID格式错误");
        }
        return R.ok(actionService.appealReview(scoreId));
    }

    @SaCheckPermission("exam:manage:edit")
    @PostMapping("/score/{id}/appeal/decide")
    public R<Map<String, Object>> appealDecide(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Long scoreId = ExamIds.parse(id);
        if (scoreId == null) {
            return R.fail("成绩ID格式错误");
        }
        Double newScore = body.get("newScore") instanceof Number n ? n.doubleValue() : null;
        return R.ok(actionService.appealDecide(scoreId, String.valueOf(body.get("action")), newScore, String.valueOf(body.get("reason"))));
    }

    @SaCheckPermission("exam:manage:edit")
    @PostMapping("/gradingTask/{id}/grade")
    public R<Map<String, Object>> grade(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Long taskId = ExamIds.parse(id);
        if (taskId == null) {
            return R.fail("任务ID格式错误");
        }
        double score = body.get("score") instanceof Number n ? n.doubleValue() : 0;
        String comment = body.get("comment") == null ? "" : String.valueOf(body.get("comment"));
        boolean review = Boolean.TRUE.equals(body.get("review"));
        return R.ok(actionService.gradeTask(taskId, score, comment, review));
    }

    // ===================== 统计 =====================

    @SaCheckPermission("exam:manage:query")
    @GetMapping("/analytics/{examId}")
    public R<Map<String, Object>> analytics(@PathVariable String examId) {
        Long id = ExamIds.parse(examId);
        if (id == null) {
            return R.fail("考试ID格式错误");
        }
        return R.ok(actionService.analytics(id));
    }
}
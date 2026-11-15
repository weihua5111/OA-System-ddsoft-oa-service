package org.flowengine.exam.application;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.exam.domain.model.entity.ExamBaseEntity;
import org.flowengine.exam.domain.repository.ExamRepository;
import org.flowengine.exam.domain.rule.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 考试管理动作应用服务（8 动作端点，复刻前端 demo/sessions+grading+exams 业务规则）。
 * <p>
 * 入场组卷 / 答题保存 / 违规上报 / 交卷判分 / 考试发布 / 成绩发布 / 申诉流转 / 统计聚合。
 * 数据以各实体 data JSON 为权威，标量列同步供过滤；规则委托 domain.rule.*（与前端单测同口径）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExamActionService {

    private final ExamRepository repo;
    private final ExamCrudService crud;

    private static final ObjectMapper M = new ObjectMapper()
            .findAndRegisterModules()
            .disable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    // ===================== 通用 JSON 读写 =====================

    private ObjectNode load(String resource, Long id) {
        ExamBaseEntity e = repo.getById(resource, id);
        if (e == null) {
            throw new ServiceException("记录不存在: " + resource + "/" + id);
        }
        try {
            ObjectNode n = e.getData() == null || e.getData().isBlank()
                    ? M.createObjectNode()
                    : (ObjectNode) M.readTree(e.getData());
            n.put("id", String.valueOf(e.getId()));
            if (e.getVersion() != null) {
                n.put("version", e.getVersion());
            }
            return n;
        } catch (Exception ex) {
            throw new ServiceException("数据解析失败: " + resource);
        }
    }

    private void save(String resource, ObjectNode node) {
        Long id = ExamCrudService.parseId(node.get("id"));
        ExamBaseEntity e = repo.getById(resource, id);
        if (e == null) {
            throw new ServiceException("记录不存在: " + resource + "/" + id);
        }
        syncScalars(resource, node, e);
        e.setData(node.toString());
        e.setUpdateBy(LoginHelper.getUserIdStr());
        e.setUpdateTime(LocalDateTime.now());
        int rows = repo.update(resource, e, e.getVersion());
        if (rows == 0) {
            throw new ServiceException("记录已被其他会话修改，请刷新后重试");
        }
    }

    private Long insert(String resource, ObjectNode node) {
        ExamBaseEntity e = repo.newEntity(resource);
        Long preset = ExamCrudService.parseId(node.get("id"));
        long id = preset != null ? preset : IdWorker.getId();
        node.put("id", String.valueOf(id));
        e.setId(id);
        syncScalars(resource, node, e);
        e.setData(node.toString());
        e.setCreateBy(LoginHelper.getUserIdStr());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(LoginHelper.getUserIdStr());
        e.setUpdateTime(LocalDateTime.now());
        repo.insert(resource, e);
        return id;
    }

    /** 批量插入：节点列表 → 实体列表，一次 JDBC batch 提交（N 行写入优于循环单条） */
    private void insertBatch(String resource, List<ObjectNode> nodes) {
        if (nodes.isEmpty()) {
            return;
        }
        String actor = LoginHelper.getUserIdStr();
        LocalDateTime now = LocalDateTime.now();
        List<ExamBaseEntity> entities = new ArrayList<>(nodes.size());
        for (ObjectNode node : nodes) {
            ExamBaseEntity e = repo.newEntity(resource);
            long id = IdWorker.getId();
            node.put("id", String.valueOf(id));
            e.setId(id);
            syncScalars(resource, node, e);
            e.setData(node.toString());
            e.setCreateBy(actor);
            e.setCreateTime(now);
            e.setUpdateBy(actor);
            e.setUpdateTime(now);
            entities.add(e);
        }
        repo.batchInsert(resource, entities);
    }

    /** 把 DTO 同名标量字段同步到实体列（供过滤） */
    private void syncScalars(String resource, ObjectNode node, ExamBaseEntity e) {
        ExamBaseEntity filled = M.convertValue(node, e.getClass());
        // 仅复制子类声明的标量字段（排除 data/id/审计/version）
        for (java.lang.reflect.Field f : e.getClass().getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                continue;
            }
            f.setAccessible(true);
            try {
                Object v = f.get(filled);
                if (v != null) {
                    f.set(e, v);
                }
            } catch (IllegalAccessException ignored) {
                // 反射读取失败跳过该列
            }
        }
    }

    private List<ObjectNode> loadAll(String resource, Map<String, String> filters) {
        List<ObjectNode> out = new ArrayList<>();
        for (ExamBaseEntity e : repo.list(resource, filters)) {
            try {
                ObjectNode n = e.getData() == null || e.getData().isBlank() ? M.createObjectNode() : (ObjectNode) M.readTree(e.getData());
                n.put("id", String.valueOf(e.getId()));
                out.add(n);
            } catch (Exception ex) {
                log.warn("[Exam] 解析 {} 失败", resource, ex);
            }
        }
        return out;
    }

    private ObjectNode findOne(String resource, Map<String, String> filters) {
        List<ObjectNode> list = loadAll(resource, filters);
        return list.isEmpty() ? null : list.get(0);
    }

    private JsonNode settings() {
        List<ObjectNode> list = loadAll("settings", Map.of());
        return list.isEmpty() ? M.createObjectNode() : list.get(0);
    }

    private String strategy() {
        return settings().path("multipleStrategy").asText("partial");
    }

    private String blankMatch() {
        return settings().path("blankMatch").asText("ignoreCase");
    }

    /** 写操作审计留痕（企业级要求：谁/何时/做了什么/对象） */
    private void audit(String action, String target, String detail) {
        ObjectNode log = M.createObjectNode();
        log.put("actor", LoginHelper.getUserIdStr());
        log.put("role", "admin");
        log.put("action", action);
        log.put("target", target);
        log.put("detail", detail);
        log.put("logTime", System.currentTimeMillis());
        insert("auditLog", log);
    }

    // ===================== 1. 入场 =====================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> enter(Long examId, Long candidateId) {
        ObjectNode exam = load("exam", examId);
        ObjectNode rel = findOne("examCandidate", Map.of("examId", String.valueOf(examId), "candidateId", String.valueOf(candidateId)));
        if (rel == null) {
            throw new ServiceException("未找到参考资格");
        }
        ObjectNode existing = findOne("session", Map.of("examId", String.valueOf(examId), "candidateId", String.valueOf(candidateId), "status", "ongoing"));
        if (existing != null) {
            return crud.toDto(repo.getById("session", ExamCrudService.parseId(existing.get("id"))));
        }
        int attempts = rel.path("attempts").asInt(0);
        ExamStateRule.EnterCheck check = ExamStateRule.canEnter(exam, attempts, rel.path("status").asText("pending"), System.currentTimeMillis());
        if (!check.ok()) {
            throw new ServiceException(check.reason());
        }
        ObjectNode paper = load("paper", ExamCrudService.parseId(exam.get("paperId")));
        List<ObjectNode> pool = loadAll("question", Map.of("status", "approved"));
        ArrayNode categories = M.valueToTree(loadAll("category", Map.of()));
        ArrayNode sections = (ArrayNode) paper.path("sections");
        long sessionId = IdWorker.getId();
        long seed = sessionId;
        List<JsonNode> snapshot = PaperRule.compose(sections, new ArrayList<>(pool), categories, seed);
        boolean shuffleQ = exam.path("antiCheat").path("shuffleQuestions").asBoolean(false) || paper.path("shuffleQuestions").asBoolean(false);
        boolean shuffleO = exam.path("antiCheat").path("shuffleOptions").asBoolean(false) || paper.path("shuffleOptions").asBoolean(false);
        if (shuffleQ) {
            snapshot = shuffleList(snapshot, seed);
        }
        ArrayNode questions = M.createArrayNode();
        for (int i = 0; i < snapshot.size(); i++) {
            JsonNode q = snapshot.get(i);
            questions.add(shuffleO ? PaperRule.shuffleOptions(q, seed + i) : q);
        }
        long now = System.currentTimeMillis();
        long duration = exam.path("duration").asLong(60);
        long end = ExamStateRule.parseTimePublic(exam.path("endTime").asText(""));
        long deadline = Math.min(now + duration * 60_000, end > 0 ? end : Long.MAX_VALUE);

        ObjectNode session = M.createObjectNode();
        session.put("id", String.valueOf(sessionId));
        session.put("examId", String.valueOf(examId));
        session.put("candidateId", String.valueOf(candidateId));
        session.set("questions", questions);
        session.set("answers", M.createObjectNode());
        session.set("marked", M.createArrayNode());
        session.put("startedAt", now);
        session.put("deadline", deadline);
        session.put("switchCount", 0);
        session.set("violations", M.createArrayNode());
        session.set("warnings", M.createArrayNode());
        session.put("status", "ongoing");
        insert("session", session);

        rel.put("attempts", attempts + 1);
        rel.put("status", "ongoing");
        save("examCandidate", rel);
        return crud.toDto(repo.getById("session", sessionId));
    }

    private List<JsonNode> shuffleList(List<JsonNode> list, long seed) {
        List<JsonNode> arr = new ArrayList<>(list);
        long[] state = {seed & 0xFFFFFFFFL};
        java.util.function.Supplier<Double> rng = () -> {
            state[0] = (state[0] + 0x6D2B79F5L) & 0xFFFFFFFFL;
            long t = state[0];
            t = mul32(t ^ (t >>> 15), 1 | t);
            t = (t + mul32(t ^ (t >>> 7), 61 | t)) ^ t;
            return ((t ^ (t >>> 14)) & 0xFFFFFFFFL) / 4294967296.0;
        };
        for (int i = arr.size() - 1; i > 0; i--) {
            int j = (int) Math.floor(rng.get() * (i + 1));
            JsonNode tmp = arr.get(i);
            arr.set(i, arr.get(j));
            arr.set(j, tmp);
        }
        return arr;
    }

    // ===================== 2. 答题保存 =====================

    @Transactional(rollbackFor = Exception.class)
    public void saveAnswer(Long sessionId, String questionId, Object answer) {
        ObjectNode session = load("session", sessionId);
        if (!"ongoing".equals(session.path("status").asText())) {
            return;
        }
        ObjectNode answers = session.has("answers") && session.get("answers").isObject()
                ? (ObjectNode) session.get("answers") : session.putObject("answers");
        answers.set(questionId, M.valueToTree(answer));
        save("session", session);
    }

    @Transactional(rollbackFor = Exception.class)
    public void toggleMark(Long sessionId, String questionId) {
        ObjectNode session = load("session", sessionId);
        ArrayNode marked = session.has("marked") && session.get("marked").isArray()
                ? (ArrayNode) session.get("marked") : session.putArray("marked");
        int idx = -1;
        for (int i = 0; i < marked.size(); i++) {
            if (marked.get(i).asText().equals(questionId)) {
                idx = i;
                break;
            }
        }
        if (idx >= 0) {
            marked.remove(idx);
        } else {
            marked.add(questionId);
        }
        save("session", session);
    }

    // ===================== 3. 违规上报 =====================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> violation(Long sessionId, String type) {
        ObjectNode session = load("session", sessionId);
        if (!"ongoing".equals(session.path("status").asText())) {
            return Map.of("action", "none");
        }
        ObjectNode exam = load("exam", ExamCrudService.parseId(session.get("examId")));
        JsonNode policy = exam.path("antiCheat");
        int switchCount = session.path("switchCount").asInt(0);
        AntiCheatRule.CheatResult r = AntiCheatRule.register(switchCount, type, policy, System.currentTimeMillis(),
                session.path("violations").size() + 1L, M::createObjectNode);
        session.put("switchCount", r.switchCount());
        if (r.violation() != null) {
            ArrayNode vs = session.has("violations") && session.get("violations").isArray()
                    ? (ArrayNode) session.get("violations") : session.putArray("violations");
            vs.add(r.violation());
        }
        save("session", session);
        if ("force_submit".equals(r.action())) {
            submit(sessionId, true);
        }
        return Map.of("action", r.action(), "switchCount", r.switchCount());
    }

    // ===================== 4. 交卷判分 =====================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> submit(Long sessionId, boolean forced) {
        ObjectNode session = load("session", sessionId);
        if (!"ongoing".equals(session.path("status").asText())) {
            return crud.toDto(repo.getById("session", sessionId));
        }
        ObjectNode exam = load("exam", ExamCrudService.parseId(session.get("examId")));
        session.put("status", forced ? "forced" : "submitted");
        session.put("submitTime", System.currentTimeMillis());

        ArrayNode questions = (ArrayNode) session.path("questions");
        JsonNode answers = session.path("answers");
        GradingRule.TotalResult total = GradingRule.gradeTotal(questions, answers, strategy(), blankMatch());

        // 主观题阅卷任务（简答 + 材料题主观子题）
        List<String> manualIds = total.manualQuestionIds();
        int manualLeaves = 0;
        for (JsonNode q : questions) {
            if (!manualIds.contains(q.path("id").asText())) {
                continue;
            }
            if ("material".equals(q.path("type").asText())) {
                for (JsonNode child : q.path("children")) {
                    String ct = child.path("type").asText();
                    if ("essay".equals(ct) || "material".equals(ct)) {
                        createTask(session, exam, child.path("id").asText(), child.path("score").asDouble(), answers.path(child.path("id").asText()));
                        manualLeaves++;
                    }
                }
            } else {
                createTask(session, exam, q.path("id").asText(), q.path("paperScore").asDouble(), answers.path(q.path("id").asText()));
                manualLeaves++;
            }
        }

        // 成绩记录（复用同会话已有记录）
        ObjectNode score = findOne("score", Map.of("sessionId", String.valueOf(sessionId)));
        boolean isNew = score == null;
        if (isNew) {
            score = M.createObjectNode();
            score.put("examId", session.path("examId").asText());
            score.put("candidateId", session.path("candidateId").asText());
            score.put("sessionId", String.valueOf(sessionId));
        }
        score.put("objectiveScore", total.objectiveScore());
        score.put("subjectiveScore", 0);
        score.put("totalScore", total.objectiveScore());
        score.put("passed", false);
        score.put("disqualified", false);
        if (isNew) {
            score.put("status", "unpublished");
            score.put("rank", 0);
            insert("score", score);
        } else {
            save("score", score);
        }

        ObjectNode rel = findOne("examCandidate", Map.of("examId", session.path("examId").asText(), "candidateId", session.path("candidateId").asText()));
        if (rel != null) {
            rel.put("status", "submitted");
            save("examCandidate", rel);
        }
        save("session", session);
        audit(forced ? "强制交卷" : "交卷", exam.path("name").asText(), "客观 " + total.objectiveScore() + " 分，待阅 " + manualLeaves + " 题");

        if (manualLeaves == 0) {
            finalizeScore(sessionId);
            if ("auto".equals(exam.path("publishMode").asText("manual"))) {
                ObjectNode s = findOne("score", Map.of("sessionId", String.valueOf(sessionId)));
                publishOne(s);
            }
        }
        return crud.toDto(repo.getById("session", sessionId));
    }

    private void createTask(ObjectNode session, ObjectNode exam, String questionId, double maxScore, JsonNode answer) {
        ObjectNode task = M.createObjectNode();
        task.put("examId", session.path("examId").asText());
        task.put("sessionId", session.path("id").asText());
        task.put("questionId", questionId);
        task.put("candidateId", session.path("candidateId").asText());
        task.set("answer", answer == null || answer.isMissingNode() ? M.createArrayNode() : answer);
        task.put("maxScore", maxScore);
        task.put("comment", "");
        task.put("grader", "");
        task.put("status", "pending");
        insert("gradingTask", task);
    }

    /** 统分：客观+主观，判定及格；全部任务完成置参考名单 graded */
    private void finalizeScore(Long sessionId) {
        ObjectNode score = findOne("score", Map.of("sessionId", String.valueOf(sessionId)));
        if (score == null) {
            return;
        }
        ObjectNode session = load("session", sessionId);
        ObjectNode exam = load("exam", ExamCrudService.parseId(session.get("examId")));
        List<ObjectNode> tasks = loadAll("gradingTask", Map.of("sessionId", String.valueOf(sessionId)));
        double subjective = 0;
        boolean allDone = true;
        for (ObjectNode t : tasks) {
            subjective += t.path("score").asDouble(0);
            if ("pending".equals(t.path("status").asText())) {
                allDone = false;
            }
        }
        double objective = score.path("objectiveScore").asDouble(0);
        double totalScore = Math.round((objective + subjective) * 100) / 100.0;
        score.put("subjectiveScore", subjective);
        score.put("totalScore", totalScore);
        score.put("passed", totalScore >= exam.path("passScore").asDouble(0));
        save("score", score);
        if (allDone) {
            ObjectNode rel = findOne("examCandidate", Map.of("examId", session.path("examId").asText(), "candidateId", session.path("candidateId").asText()));
            if (rel != null) {
                rel.put("status", "graded");
                save("examCandidate", rel);
            }
        }
    }

    // ===================== 5. 考试发布 =====================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> publishExam(Long examId) {
        ObjectNode exam = load("exam", examId);
        List<String> errors = ExamStateRule.validatePublish(exam);
        if (!errors.isEmpty()) {
            throw new ServiceException("发布校验未通过：" + String.join("；", errors));
        }
        if (!ExamStateRule.canTransition(exam.path("status").asText(), "published")) {
            throw new ServiceException("当前状态不允许发布");
        }
        exam.put("status", "published");
        save("exam", exam);
        int added = assignByScope(exam);
        audit("发布考试", exam.path("name").asText(), "参考名单 " + added + " 人");
        exam.put("assignedCount", added);
        return crud.toDto(repo.getById("exam", examId));
    }

    private int assignByScope(ObjectNode exam) {
        JsonNode scope = exam.path("scope");
        String type = scope.path("type").asText("all");
        List<ObjectNode> candidates = loadAll("candidate", Map.of("status", "active"));
        List<String> targetIds = new ArrayList<>();
        for (ObjectNode c : candidates) {
            String cid = c.path("id").asText();
            if ("all".equals(type)) {
                targetIds.add(cid);
            } else if ("dept".equals(type)) {
                for (JsonNode d : scope.path("depts")) {
                    if (d.asText().equals(c.path("dept").asText())) {
                        targetIds.add(cid);
                    }
                }
            } else {
                for (JsonNode idNode : scope.path("candidateIds")) {
                    if (idNode.asText().equals(cid)) {
                        targetIds.add(cid);
                    }
                }
            }
        }
        String examId = exam.path("id").asText();
        List<ObjectNode> existing = loadAll("examCandidate", Map.of("examId", examId));
        java.util.Set<String> existingIds = new java.util.HashSet<>();
        existing.forEach(e -> existingIds.add(e.path("candidateId").asText()));
        int seq = existing.size();
        String code = exam.path("name").asText("").replaceAll("[^A-Za-z0-9]", "");
        code = (code.isEmpty() ? "EXAM" : code.substring(0, Math.min(4, code.length()))).toUpperCase();
        List<ObjectNode> batch = new ArrayList<>();
        for (String cid : targetIds) {
            if (existingIds.contains(cid)) {
                continue;
            }
            seq++;
            ObjectNode rel = M.createObjectNode();
            rel.put("examId", examId);
            rel.put("candidateId", cid);
            rel.put("ticketNo", code + String.format("%04d", seq));
            rel.put("attempts", 0);
            rel.put("status", "pending");
            batch.add(rel);
        }
        insertBatch("examCandidate", batch);
        return batch.size();
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> transition(Long examId, String to) {
        ObjectNode exam = load("exam", examId);
        String stored = exam.path("status").asText();
        String effective = ExamStateRule.deriveStatus(exam, System.currentTimeMillis());
        // 先按时间自动推进到有效态（published→ongoing→ended），再做手动流转
        String from = stored;
        if (!stored.equals(effective) && ExamStateRule.canTransition(stored, effective)) {
            from = effective;
        }
        if (!ExamStateRule.canTransition(from, to)) {
            if (to.equals(effective)) {
                exam.put("status", to);
                save("exam", exam);
                audit("考试状态流转", exam.path("name").asText(), stored + " → " + to);
                return crud.toDto(repo.getById("exam", examId));
            }
            throw new ServiceException("不允许从 " + from + " 流转到 " + to);
        }
        exam.put("status", to);
        save("exam", exam);
        audit("考试状态流转", exam.path("name").asText(), from + " → " + to);
        return crud.toDto(repo.getById("exam", examId));
    }

    // ===================== 6. 成绩发布 =====================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> publishScores(Long examId, List<Long> scoreIds) {
        List<ObjectNode> targets = loadAll("score", Map.of("examId", String.valueOf(examId)));
        int published = 0;
        int issued = 0;
        for (ObjectNode s : targets) {
            if (scoreIds != null && !scoreIds.isEmpty() && !scoreIds.contains(ExamCrudService.parseId(s.get("id")))) {
                continue;
            }
            if (!"unpublished".equals(s.path("status").asText())) {
                continue;
            }
            publishOne(s);
            published++;
            if (issueCert(s)) {
                issued++;
            }
        }
        rankExam(examId);
        audit("发布成绩", String.valueOf(examId), "公布 " + published + " 条，发证 " + issued + " 张");
        return Map.of("published", published, "issued", issued);
    }

    private void publishOne(ObjectNode score) {
        score.put("status", "published");
        score.put("publishedAt", System.currentTimeMillis());
        save("score", score);
        issueCert(score);
    }

    private void rankExam(Long examId) {
        List<ObjectNode> all = loadAll("score", Map.of("examId", String.valueOf(examId)));
        List<JsonNode> best = ScoreRule.bestOfAttempts(new ArrayList<>(all));
        StatsRule.rank(best);
        // 考生 → 名次 映射，单次遍历写回（避免 best×all 嵌套循环的重复保存）
        Map<String, Integer> rankByCandidate = new java.util.HashMap<>();
        for (JsonNode b : best) {
            rankByCandidate.put(b.path("candidateId").asText(), b.path("rank").asInt());
        }
        for (ObjectNode s : all) {
            Integer rank = rankByCandidate.get(s.path("candidateId").asText());
            if (rank != null && s.path("rank").asInt(-1) != rank) {
                s.put("rank", rank);
                save("score", s);
            }
        }
    }

    private boolean issueCert(ObjectNode score) {
        ObjectNode exam = load("exam", ExamCrudService.parseId(score.get("examId")));
        if (!CertificateRule.shouldIssue(score, exam)) {
            return false;
        }
        ObjectNode existing = findOne("certificate", Map.of("scoreId", score.path("id").asText(), "status", "valid"));
        if (existing != null) {
            return false;
        }
        String examId = score.path("examId").asText();
        int seq = loadAll("certificate", Map.of("examId", examId)).size() + 1;
        String code = exam.path("name").asText("").replaceAll("[^A-Za-z0-9]", "");
        code = (code.isEmpty() ? "EXAM" : code.substring(0, Math.min(4, code.length()))).toUpperCase() + examId.substring(Math.max(0, examId.length() - 2));
        ObjectNode cert = M.createObjectNode();
        cert.put("certNo", CertificateRule.generateCertNo(code, seq));
        cert.put("templateId", exam.path("certTemplateId").asText());
        cert.put("scoreId", score.path("id").asText());
        cert.put("examId", examId);
        cert.put("candidateId", score.path("candidateId").asText());
        cert.put("issuedAt", System.currentTimeMillis());
        cert.put("status", "valid");
        insert("certificate", cert);
        return true;
    }

    // ===================== 7. 申诉流转 =====================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> appealSubmit(Long scoreId, String reason) {
        ObjectNode score = load("score", scoreId);
        if (score.path("disqualified").asBoolean(false)) {
            throw new ServiceException("违纪成绩不可申诉");
        }
        String status = score.path("status").asText();
        if (!status.equals("published") && !status.equals("adjusted")) {
            throw new ServiceException("成绩公布后才能申诉");
        }
        if (reason == null || reason.isBlank()) {
            throw new ServiceException("申诉理由必填");
        }
        ObjectNode appeal = M.createObjectNode();
        appeal.put("reason", reason);
        appeal.put("status", "pending");
        appeal.put("submittedAt", System.currentTimeMillis());
        appeal.put("handler", "");
        appeal.put("result", "");
        appeal.set("history", M.createArrayNode());
        score.set("appeal", appeal);
        score.put("status", "appealing");
        save("score", score);
        audit("提交申诉", String.valueOf(scoreId), reason);
        return crud.toDto(repo.getById("score", scoreId));
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> appealReview(Long scoreId) {
        ObjectNode score = load("score", scoreId);
        if (!score.path("appeal").isObject()) {
            throw new ServiceException("该成绩无申诉记录");
        }
        ObjectNode appeal = (ObjectNode) score.path("appeal");
        if (!ScoreRule.canAppealTransition(appeal.path("status").asText(), "reviewing")) {
            throw new ServiceException("当前申诉状态不允许受理");
        }
        appeal.put("status", "reviewing");
        save("score", score);
        audit("受理申诉", String.valueOf(scoreId), "");
        return crud.toDto(repo.getById("score", scoreId));
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> appealDecide(Long scoreId, String action, Double newScore, String reason) {
        ObjectNode score = load("score", scoreId);
        if (!score.path("appeal").isObject()) {
            throw new ServiceException("该成绩无申诉记录");
        }
        ObjectNode appeal = (ObjectNode) score.path("appeal");
        String to = "uphold".equals(action) ? "upheld" : "adjusted";
        if (!ScoreRule.canAppealTransition(appeal.path("status").asText(), to)) {
            throw new ServiceException("当前申诉状态不允许该操作");
        }
        if (reason == null || reason.isBlank()) {
            throw new ServiceException("复核理由必填");
        }
        String by = LoginHelper.getUserIdStr();
        long now = System.currentTimeMillis();
        if ("adjust".equals(action)) {
            if (newScore == null) {
                throw new ServiceException("改判必须填写新分");
            }
            ObjectNode hist = M.createObjectNode();
            hist.put("from", score.path("totalScore").asDouble());
            hist.put("to", newScore);
            hist.put("by", by);
            hist.put("reason", reason);
            hist.put("time", now);
            ((ArrayNode) appeal.path("history")).add(hist);
            score.put("totalScore", newScore);
            score.put("status", "adjusted");
            ObjectNode exam = load("exam", ExamCrudService.parseId(score.get("examId")));
            score.put("passed", newScore >= exam.path("passScore").asDouble(0));
        } else {
            score.put("status", "published");
        }
        appeal.put("status", to);
        appeal.put("handler", by);
        appeal.put("result", reason);
        save("score", score);
        rankExam(ExamCrudService.parseId(score.get("examId")));
        issueCert(score);
        audit("申诉复核", String.valueOf(scoreId), "uphold".equals(action) ? "维持原分" : "改判为 " + newScore + " 分");
        return crud.toDto(repo.getById("score", scoreId));
    }

    // ===================== 8. 统计聚合 =====================

    public Map<String, Object> analytics(Long examId) {
        ObjectNode exam = load("exam", examId);
        ObjectNode paper = load("paper", ExamCrudService.parseId(exam.get("paperId")));
        double passScore = exam.path("passScore").asDouble(60);
        double totalScore = paper.path("totalScore").asDouble(100);
        List<ObjectNode> scores = loadAll("score", Map.of("examId", String.valueOf(examId)));
        List<Double> totals = new ArrayList<>();
        for (ObjectNode s : scores) {
            if (!s.path("disqualified").asBoolean(false)) {
                totals.add(s.path("totalScore").asDouble(0));
            }
        }
        StatsRule.Summary summary = StatsRule.summary(totals, passScore);
        int[] buckets = StatsRule.buckets(totals, totalScore);
        int relCount = loadAll("examCandidate", Map.of("examId", String.valueOf(examId))).size();
        int sessionCount = loadAll("session", Map.of("examId", String.valueOf(examId))).size();
        Map<String, Object> out = new java.util.LinkedHashMap<>();
        out.put("summary", summary);
        out.put("buckets", buckets);
        out.put("attendRate", relCount == 0 ? 0 : Math.round((double) sessionCount / relCount * 100));
        out.put("totalScore", totalScore);
        out.put("passScore", passScore);
        return out;
    }

    // ===================== 阅卷批改 =====================

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> gradeTask(Long taskId, double score, String comment, boolean review) {
        ObjectNode task = load("gradingTask", taskId);
        double max = task.path("maxScore").asDouble(0);
        if (score < 0 || score > max) {
            throw new ServiceException("分数必须在 0–" + max + " 之间");
        }
        task.put("score", score);
        task.put("comment", comment == null ? "" : comment);
        task.put("grader", LoginHelper.getUserIdStr());
        task.put("status", review ? "reviewed" : "graded");
        task.put("gradedAt", System.currentTimeMillis());
        save("gradingTask", task);
        audit(review ? "复核" : "批改", String.valueOf(taskId), score + "/" + max + " 分");
        Long sessionId = ExamCrudService.parseId(task.get("sessionId"));
        finalizeScore(sessionId);
        // 自动公布：该考试全部任务完成
        ObjectNode exam = load("exam", ExamCrudService.parseId(task.get("examId")));
        if ("auto".equals(exam.path("publishMode").asText("manual"))) {
            List<ObjectNode> tasks = loadAll("gradingTask", Map.of("examId", task.path("examId").asText()));
            boolean allDone = tasks.stream().noneMatch(t -> "pending".equals(t.path("status").asText()));
            if (allDone && !tasks.isEmpty()) {
                publishScores(ExamCrudService.parseId(task.get("examId")), null);
            }
        }
        return crud.toDto(repo.getById("gradingTask", taskId));
    }

    /** 32 位乘法取低 32 位（替代 Math.imul，兼容编译 release） */
    private static long mul32(long a, long b) {
        return (a * b) & 0xFFFFFFFFL;
    }
}
package org.flowengine.exam.application;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.exam.domain.model.entity.ExamBaseEntity;
import org.flowengine.exam.domain.rule.CertificateRule;
import org.flowengine.exam.domain.rule.ExamStateRule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mockStatic;

/**
 * ExamActionService 行为锁定测试（纯规则搬实体前先锁当前行为：文案/顺序/边界逐字）。
 * 内存仓储 + LoginHelper 静态桩，不连库不启 Spring。
 */
@Tag("dev")
class ExamActionServiceTest {

    private static final ObjectMapper M = new ObjectMapper()
            .findAndRegisterModules()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    private ExamInMemoryRepository repo;
    private ExamActionService service;
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        repo = new ExamInMemoryRepository();
        service = new ExamActionService(repo, new ExamCrudService(repo));
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("1");
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    private ObjectNode obj() {
        return M.createObjectNode();
    }

    private ObjectNode data(String resource, long id) throws Exception {
        ExamBaseEntity e = repo.table(resource).get(id);
        assertNotNull(e, resource + "/" + id + " 应已落库");
        return (ObjectNode) M.readTree(e.getData());
    }

    private String iso(LocalDateTime t) {
        return t.toString();
    }

    // ===================== 申诉提交守卫 =====================

    private void seedScore(long id, String status, boolean disqualified) {
        ObjectNode s = obj();
        s.put("examId", "1");
        s.put("candidateId", "30");
        s.put("sessionId", "20");
        s.put("status", status);
        s.put("disqualified", disqualified);
        s.put("totalScore", 80);
        repo.seed("score", id, s);
    }

    @Test
    void 申诉_违纪优先于状态与理由校验() {
        seedScore(40, "unpublished", true);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.appealSubmit(40L, null));
        assertEquals("违纪成绩不可申诉", ex.getMessage());
    }

    @Test
    void 申诉_未公布成绩拒绝() {
        seedScore(40, "unpublished", false);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.appealSubmit(40L, "理由"));
        assertEquals("成绩公布后才能申诉", ex.getMessage());
    }

    @Test
    void 申诉_状态校验先于理由校验() {
        seedScore(40, "unpublished", false);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.appealSubmit(40L, " "));
        assertEquals("成绩公布后才能申诉", ex.getMessage());
    }

    @Test
    void 申诉_理由空白拒绝() {
        seedScore(40, "published", false);
        assertEquals("申诉理由必填",
                assertThrows(ServiceException.class, () -> service.appealSubmit(40L, null)).getMessage());
        assertEquals("申诉理由必填",
                assertThrows(ServiceException.class, () -> service.appealSubmit(40L, "  ")).getMessage());
    }

    @Test
    void 申诉_已公布成绩成功受理并留痕() throws Exception {
        seedScore(40, "published", false);
        service.appealSubmit(40L, "分数有误");
        ObjectNode s = data("score", 40);
        assertEquals("appealing", s.path("status").asText());
        ObjectNode appeal = (ObjectNode) s.path("appeal");
        assertEquals("分数有误", appeal.path("reason").asText());
        assertEquals("pending", appeal.path("status").asText());
        assertEquals("", appeal.path("handler").asText());
        assertEquals("", appeal.path("result").asText());
        assertTrue(appeal.path("history").isArray());
        assertEquals(0, appeal.path("history").size());
        assertTrue(appeal.path("submittedAt").asLong() > 0);
        assertEquals(1, repo.table("auditLog").size());
        ObjectNode log = (ObjectNode) M.readTree(repo.table("auditLog").values().iterator().next().getData());
        assertEquals("提交申诉", log.path("action").asText());
        assertEquals("1", log.path("actor").asText());
    }

    @Test
    void 申诉_改判成绩可申诉() throws Exception {
        seedScore(40, "adjusted", false);
        service.appealSubmit(40L, "仍有异议");
        assertEquals("appealing", data("score", 40).path("status").asText());
    }

    // ===================== 申诉复核守卫 =====================

    private void seedScoreWithAppeal(long id, String appealStatus) {
        ObjectNode s = obj();
        s.put("examId", "1");
        s.put("candidateId", "30");
        s.put("sessionId", "20");
        s.put("status", "appealing");
        s.put("disqualified", false);
        s.put("totalScore", 80);
        ObjectNode appeal = s.putObject("appeal");
        appeal.put("status", appealStatus);
        appeal.put("reason", "分数有误");
        appeal.put("handler", "");
        appeal.put("result", "");
        appeal.putArray("history");
        repo.seed("score", id, s);
        ObjectNode exam = obj();
        exam.put("name", "安全考试");
        exam.put("passScore", 60);
        exam.put("certTemplateId", "");
        repo.seed("exam", 1, exam);
    }

    @Test
    void 复核_申诉状态校验先于理由校验() {
        seedScoreWithAppeal(40, "pending");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.appealDecide(40L, "uphold", null, null));
        assertEquals("当前申诉状态不允许该操作", ex.getMessage());
    }

    @Test
    void 复核_理由空白拒绝() {
        seedScoreWithAppeal(40, "reviewing");
        assertEquals("复核理由必填",
                assertThrows(ServiceException.class, () -> service.appealDecide(40L, "uphold", null, null)).getMessage());
        assertEquals("复核理由必填",
                assertThrows(ServiceException.class, () -> service.appealDecide(40L, "uphold", null, " ")).getMessage());
    }

    @Test
    void 复核_改判缺新分拒绝() {
        seedScoreWithAppeal(40, "reviewing");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.appealDecide(40L, "adjust", null, "核分无误"));
        assertEquals("改判必须填写新分", ex.getMessage());
    }

    @Test
    void 复核_维持原分成功() throws Exception {
        seedScoreWithAppeal(40, "reviewing");
        service.appealDecide(40L, "uphold", null, "维持原判");
        ObjectNode s = data("score", 40);
        assertEquals("published", s.path("status").asText());
        assertEquals("upheld", s.path("appeal").path("status").asText());
        assertEquals("1", s.path("appeal").path("handler").asText());
        assertEquals("维持原判", s.path("appeal").path("result").asText());
    }

    // ===================== 批改分数区间 =====================

    private void seedTask(long id, double maxScore) {
        ObjectNode t = obj();
        t.put("examId", "1");
        t.put("sessionId", "20");
        t.put("questionId", "101");
        t.put("candidateId", "30");
        t.put("maxScore", maxScore);
        t.put("status", "pending");
        repo.seed("gradingTask", id, t);
        ObjectNode exam = obj();
        exam.put("name", "安全考试");
        exam.put("publishMode", "manual");
        repo.seed("exam", 1, exam);
    }

    @Test
    void 批改_负分拒绝且文案带满分() {
        seedTask(70, 10);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.gradeTask(70L, -1, "x", false));
        assertEquals("分数必须在 0–10.0 之间", ex.getMessage());
    }

    @Test
    void 批改_超满分拒绝() {
        seedTask(70, 10);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.gradeTask(70L, 10.5, "x", false));
        assertEquals("分数必须在 0–10.0 之间", ex.getMessage());
    }

    @Test
    void 批改_零分边界放行() throws Exception {
        seedTask(70, 10);
        service.gradeTask(70L, 0, "未作答", false);
        ObjectNode t = data("gradingTask", 70);
        assertEquals(0.0, t.path("score").asDouble());
        assertEquals("graded", t.path("status").asText());
        assertEquals("1", t.path("grader").asText());
        assertEquals("未作答", t.path("comment").asText());
    }

    @Test
    void 批改_满分边界放行且置graded() throws Exception {
        seedTask(70, 10);
        service.gradeTask(70L, 10, null, false);
        ObjectNode t = data("gradingTask", 70);
        assertEquals(10.0, t.path("score").asDouble());
        assertEquals("graded", t.path("status").asText());
        assertEquals("", t.path("comment").asText());
        assertTrue(t.path("gradedAt").asLong() > 0);
    }

    @Test
    void 批改_复核置reviewed() throws Exception {
        seedTask(70, 10);
        service.gradeTask(70L, 8, "复核通过", true);
        assertEquals("reviewed", data("gradingTask", 70).path("status").asText());
    }

    // ===================== 发布考试：编码与准考证号 =====================

    private void seedPublishableExam(long id, String name, ObjectNode scope) {
        ObjectNode exam = obj();
        exam.put("name", name);
        exam.put("status", "draft");
        exam.put("paperId", "10");
        exam.put("startTime", iso(LocalDateTime.now().plusHours(1)));
        exam.put("endTime", iso(LocalDateTime.now().plusHours(2)));
        exam.put("duration", 60);
        exam.set("scope", scope);
        repo.seed("exam", id, exam);
    }

    private void seedCandidate(long id, String dept, String status) {
        ObjectNode c = obj();
        c.put("name", "考生" + id);
        c.put("dept", dept);
        c.put("status", status);
        repo.seed("candidate", id, c);
    }

    private ObjectNode allScope() {
        ObjectNode scope = obj();
        scope.put("type", "all");
        return scope;
    }

    @Test
    void 发布_准考证码取名称字母数字前四位() throws Exception {
        seedPublishableExam(1, "安全生产2026A", allScope());
        seedCandidate(31, "d1", "active");
        service.publishExam(1L);
        assertEquals(1, repo.table("examCandidate").size());
        ObjectNode rel = data("examCandidate", repo.table("examCandidate").keySet().iterator().next());
        assertEquals("20260001", rel.path("ticketNo").asText());
        assertEquals(0, rel.path("attempts").asInt());
        assertEquals("pending", rel.path("status").asText());
    }

    @Test
    void 发布_纯中文名回退EXAM且按已有名单续号() throws Exception {
        seedPublishableExam(1, "安全生产", allScope());
        seedCandidate(31, "d1", "active");
        seedCandidate(32, "d2", "active");
        ObjectNode existing = obj();
        existing.put("examId", "1");
        existing.put("candidateId", "31");
        existing.put("ticketNo", "EXAM0001");
        existing.put("attempts", 0);
        existing.put("status", "pending");
        repo.seed("examCandidate", 21, existing);
        service.publishExam(1L);
        assertEquals(2, repo.table("examCandidate").size());
        boolean found = false;
        for (ExamBaseEntity e : repo.table("examCandidate").values()) {
            ObjectNode rel = (ObjectNode) M.readTree(e.getData());
            if ("32".equals(rel.path("candidateId").asText())) {
                assertEquals("EXAM0002", rel.path("ticketNo").asText());
                found = true;
            }
        }
        assertTrue(found, "应为考生32新增名单");
    }

    @Test
    void 发布_部门范围只匹配同部门且在籍考生() {
        ObjectNode scope = obj();
        scope.put("type", "dept");
        scope.putArray("depts").add("d1");
        seedPublishableExam(1, "安全考试", scope);
        seedCandidate(31, "d1", "active");
        seedCandidate(32, "d2", "active");
        seedCandidate(33, "d1", "inactive");
        service.publishExam(1L);
        assertEquals(1, repo.table("examCandidate").size());
    }

    @Test
    void 发布_指定考生范围已有名单不重发() {
        ObjectNode scope = obj();
        scope.put("type", "candidates");
        scope.putArray("candidateIds").add("32");
        seedPublishableExam(1, "安全考试", scope);
        seedCandidate(31, "d1", "active");
        seedCandidate(32, "d2", "active");
        ObjectNode existing = obj();
        existing.put("examId", "1");
        existing.put("candidateId", "32");
        existing.put("ticketNo", "EXAM0001");
        existing.put("attempts", 0);
        existing.put("status", "pending");
        repo.seed("examCandidate", 21, existing);
        service.publishExam(1L);
        assertEquals(1, repo.table("examCandidate").size());
    }

    // ===================== 成绩发布：证书编号 =====================

    private void seedCertExam(long examId) {
        ObjectNode exam = obj();
        exam.put("name", "安全生产");
        exam.put("passScore", 60);
        exam.put("certTemplateId", "t1");
        repo.seed("exam", examId, exam);
        ObjectNode s = obj();
        s.put("examId", String.valueOf(examId));
        s.put("candidateId", "30");
        s.put("sessionId", "20");
        s.put("status", "unpublished");
        s.put("passed", true);
        s.put("disqualified", false);
        s.put("totalScore", 80);
        repo.seed("score", 40, s);
    }

    @Test
    void 发布成绩_证书编号含考试码与ID尾两位() throws Exception {
        seedCertExam(1234567890L);
        Map<String, Object> out = service.publishScores(1234567890L, null);
        assertEquals(1, out.get("published"));
        // 20261212-修复裁决：issued 取 publishOne 内部真实发证结果，发证 1 人 issued=1（原二次 issueCert 恒 0 已修）。
        assertEquals(1, out.get("issued"));
        assertEquals(1, repo.table("certificate").size());
        ObjectNode cert = (ObjectNode) M.readTree(repo.table("certificate").values().iterator().next().getData());
        String certNo = cert.path("certNo").asText();
        assertTrue(certNo.matches("^CERT-EXAM90-0001-[0-9A-Z]$"), "实际编号: " + certNo);
        assertTrue(CertificateRule.validateCertNo(certNo));
        assertEquals("t1", cert.path("templateId").asText());
        assertEquals("40", cert.path("scoreId").asText());
        assertEquals("valid", cert.path("status").asText());
    }

    @Test
    void 发布成绩_已有有效证书不重复发() {
        seedCertExam(1234567890L);
        ObjectNode existing = obj();
        existing.put("examId", "1234567890");
        existing.put("scoreId", "40");
        existing.put("candidateId", "30");
        existing.put("certNo", "CERT-EXAM90-0001-A");
        existing.put("status", "valid");
        repo.seed("certificate", 60, existing);
        Map<String, Object> out = service.publishScores(1234567890L, null);
        assertEquals(1, out.get("published"));
        // 已有有效证书：publishOne 内部 issueCert 返回 false，issued=0 且不重复落证
        assertEquals(0, out.get("issued"));
        assertEquals(1, repo.table("certificate").size());
    }

    @Test
    void 发布成绩_序号按考试证书数续接() throws Exception {
        seedCertExam(1234567890L);
        ObjectNode other = obj();
        other.put("examId", "1234567890");
        other.put("scoreId", "99");
        other.put("candidateId", "31");
        other.put("certNo", "CERT-EXAM90-0001-A");
        other.put("status", "valid");
        repo.seed("certificate", 60, other);
        Map<String, Object> out = service.publishScores(1234567890L, null);
        // 新发 1 张 issued=1，证书按考试已有证书数续接 seq=2 落库
        assertEquals(1, out.get("issued"));
        boolean found = false;
        for (ExamBaseEntity e : repo.table("certificate").values()) {
            ObjectNode cert = (ObjectNode) M.readTree(e.getData());
            if ("40".equals(cert.path("scoreId").asText())) {
                assertTrue(cert.path("certNo").asText().matches("^CERT-EXAM90-0002-[0-9A-Z]$"));
                found = true;
            }
        }
        assertTrue(found);
    }

    // ===================== 成绩发布：issued 计数修复（20261212 用户裁决） =====================

    private void seedCertScore(long examId, long scoreId, long candidateId, boolean passed, boolean disqualified) {
        ObjectNode s = obj();
        s.put("examId", String.valueOf(examId));
        s.put("candidateId", String.valueOf(candidateId));
        s.put("sessionId", String.valueOf(scoreId + 100));
        s.put("status", "unpublished");
        s.put("passed", passed);
        s.put("disqualified", disqualified);
        s.put("totalScore", passed ? 80 : 40);
        repo.seed("score", scoreId, s);
    }

    private void seedCertOnlyExam(long examId) {
        ObjectNode exam = obj();
        exam.put("name", "安全生产");
        exam.put("passScore", 60);
        exam.put("certTemplateId", "t1");
        repo.seed("exam", examId, exam);
    }

    @Test
    void 发布成绩_发证N人issued为N且计数与落库一致() throws Exception {
        seedCertOnlyExam(1234567890L);
        seedCertScore(1234567890L, 40, 30, true, false);
        seedCertScore(1234567890L, 41, 31, true, false);
        seedCertScore(1234567890L, 42, 32, true, false);
        Map<String, Object> out = service.publishScores(1234567890L, null);
        assertEquals(3, out.get("published"));
        assertEquals(3, out.get("issued"));
        assertEquals(3, repo.table("certificate").size());
        Set<String> certScoreIds = new HashSet<>();
        for (ExamBaseEntity e : repo.table("certificate").values()) {
            ObjectNode cert = (ObjectNode) M.readTree(e.getData());
            assertEquals("valid", cert.path("status").asText());
            assertTrue(CertificateRule.validateCertNo(cert.path("certNo").asText()));
            certScoreIds.add(cert.path("scoreId").asText());
        }
        assertEquals(Set.of("40", "41", "42"), certScoreIds);
        ObjectNode log = (ObjectNode) M.readTree(repo.table("auditLog").values().iterator().next().getData());
        assertEquals("公布 3 条，发证 3 张", log.path("detail").asText());
    }

    @Test
    void 发布成绩_未及格或违纪不发证不计issued() {
        seedCertOnlyExam(1234567890L);
        seedCertScore(1234567890L, 40, 30, true, false);
        seedCertScore(1234567890L, 41, 31, false, false);
        seedCertScore(1234567890L, 42, 32, true, true);
        Map<String, Object> out = service.publishScores(1234567890L, null);
        assertEquals(3, out.get("published"));
        assertEquals(1, out.get("issued"));
        assertEquals(1, repo.table("certificate").size());
    }

    @Test
    void 发布成绩_已有证书与新发证混合只计新发() {
        seedCertOnlyExam(1234567890L);
        seedCertScore(1234567890L, 40, 30, true, false);
        seedCertScore(1234567890L, 41, 31, true, false);
        ObjectNode existing = obj();
        existing.put("examId", "1234567890");
        existing.put("scoreId", "40");
        existing.put("candidateId", "30");
        existing.put("certNo", "CERT-EXAM90-0001-A");
        existing.put("status", "valid");
        repo.seed("certificate", 60, existing);
        Map<String, Object> out = service.publishScores(1234567890L, null);
        assertEquals(2, out.get("published"));
        assertEquals(1, out.get("issued"));
        assertEquals(2, repo.table("certificate").size());
    }

    @Test
    void 发布成绩_指定scoreIds子集计数只含子集() throws Exception {
        seedCertOnlyExam(1234567890L);
        seedCertScore(1234567890L, 40, 30, true, false);
        seedCertScore(1234567890L, 41, 31, true, false);
        Map<String, Object> out = service.publishScores(1234567890L, List.of(41L));
        assertEquals(1, out.get("published"));
        assertEquals(1, out.get("issued"));
        assertEquals("unpublished", data("score", 40).path("status").asText());
        assertEquals("published", data("score", 41).path("status").asText());
        assertEquals(1, repo.table("certificate").size());
        ObjectNode cert = (ObjectNode) M.readTree(repo.table("certificate").values().iterator().next().getData());
        assertEquals("41", cert.path("scoreId").asText());
    }

    // ===================== 发布考试：assignedCount 死写入清除（20261212 用户裁决） =====================

    @Test
    void 发布考试_assignedCount死写入已清除且名单审计为真实值() throws Exception {
        seedPublishableExam(1, "安全考试", allScope());
        seedCandidate(31, "d1", "active");
        seedCandidate(32, "d2", "active");
        Map<String, Object> dto = service.publishExam(1L);
        // 全仓取证零读方：原 exam.put("assignedCount", added) 在 save 之后、响应重读库之前，纯死写入
        assertFalse(dto.containsKey("assignedCount"), "响应 DTO 不应含 assignedCount");
        assertFalse(data("exam", 1).has("assignedCount"), "落库 data 不应含 assignedCount");
        assertEquals(2, repo.table("examCandidate").size());
        ObjectNode log = (ObjectNode) M.readTree(repo.table("auditLog").values().iterator().next().getData());
        assertEquals("发布考试", log.path("action").asText());
        assertEquals("参考名单 2 人", log.path("detail").asText());
    }

    // ===================== 入场：截止时间与乱序 =====================

    private void seedEnterFixture(String endTime, boolean shuffleQuestions) {
        ObjectNode exam = obj();
        exam.put("name", "测试考试");
        exam.put("status", "ongoing");
        exam.put("startTime", iso(LocalDateTime.now().minusMinutes(10)));
        exam.put("endTime", endTime);
        exam.put("duration", 60);
        exam.put("maxAttempts", 1);
        exam.put("lateMinutes", 15);
        exam.put("paperId", "10");
        ObjectNode anti = exam.putObject("antiCheat");
        anti.put("shuffleQuestions", shuffleQuestions);
        anti.put("shuffleOptions", false);
        repo.seed("exam", 1, exam);

        ObjectNode rel = obj();
        rel.put("examId", "1");
        rel.put("candidateId", "30");
        rel.put("attempts", 0);
        rel.put("status", "pending");
        repo.seed("examCandidate", 20, rel);

        ObjectNode paper = obj();
        ArrayNode secs = paper.putArray("sections");
        ObjectNode sec = secs.addObject();
        sec.put("questionType", "single");
        sec.put("scoreEach", 5);
        ArrayNode ids = sec.putArray("questionIds");
        ids.add("101");
        ids.add("102");
        ids.add("103");
        repo.seed("paper", 10, paper);

        for (long qid : new long[]{101, 102, 103}) {
            ObjectNode q = obj();
            q.put("type", "single");
            q.put("score", 5);
            q.put("difficulty", 3);
            q.put("status", "approved");
            q.put("categoryId", "50");
            q.putArray("answer").add("A");
            ArrayNode opts = q.putArray("options");
            for (String k : new String[]{"A", "B", "C", "D"}) {
                ObjectNode o = opts.addObject();
                o.put("key", k);
                o.put("text", "选项" + k);
            }
            repo.seed("question", qid, q);
        }
        ObjectNode cat = obj();
        cat.put("name", "默认");
        cat.put("parentId", "");
        repo.seed("category", 50, cat);
    }

    private ObjectNode enteredSession() throws Exception {
        assertEquals(1, repo.table("session").size());
        return (ObjectNode) M.readTree(repo.table("session").values().iterator().next().getData());
    }

    @Test
    void 入场_截止时间取考试结束与时长较早者() throws Exception {
        String end = iso(LocalDateTime.now().plusMinutes(10));
        seedEnterFixture(end, false);
        service.enter(1L, 30L);
        assertEquals(ExamStateRule.parseTimePublic(end), enteredSession().path("deadline").asLong());
    }

    @Test
    void 入场_结束时间较远时按作答时长() throws Exception {
        seedEnterFixture(iso(LocalDateTime.now().plusHours(3)), false);
        long before = System.currentTimeMillis();
        service.enter(1L, 30L);
        long after = System.currentTimeMillis();
        long deadline = enteredSession().path("deadline").asLong();
        assertTrue(deadline >= before + 60 * 60_000 && deadline <= after + 60 * 60_000,
                "deadline 应为当前时间+60分钟: " + deadline);
    }

    @Test
    void 入场_未开乱序保持组卷顺序() throws Exception {
        seedEnterFixture(iso(LocalDateTime.now().plusHours(3)), false);
        service.enter(1L, 30L);
        List<String> ids = new ArrayList<>();
        enteredSession().path("questions").forEach(q -> ids.add(q.path("id").asText()));
        assertEquals(List.of("101", "102", "103"), ids);
    }

    @Test
    void 入场_开启乱序仍为同一题目集合() throws Exception {
        seedEnterFixture(iso(LocalDateTime.now().plusHours(3)), true);
        service.enter(1L, 30L);
        Set<String> ids = new HashSet<>();
        enteredSession().path("questions").forEach(q -> ids.add(q.path("id").asText()));
        assertEquals(Set.of("101", "102", "103"), ids);
    }

    // ===================== 统计：出勤率 =====================

    private void seedAnalyticsFixture(int relCount, int sessionCount) {
        ObjectNode exam = obj();
        exam.put("name", "安全考试");
        exam.put("passScore", 60);
        exam.put("paperId", "10");
        repo.seed("exam", 1, exam);
        ObjectNode paper = obj();
        paper.put("totalScore", 100);
        repo.seed("paper", 10, paper);
        double[] totals = {70, 50, 90};
        for (int i = 0; i < totals.length; i++) {
            ObjectNode s = obj();
            s.put("examId", "1");
            s.put("candidateId", String.valueOf(30 + i));
            s.put("totalScore", totals[i]);
            s.put("disqualified", i == 2);
            repo.seed("score", 41 + i, s);
        }
        for (int i = 0; i < relCount; i++) {
            ObjectNode rel = obj();
            rel.put("examId", "1");
            rel.put("candidateId", String.valueOf(30 + i));
            repo.seed("examCandidate", 21 + i, rel);
        }
        for (int i = 0; i < sessionCount; i++) {
            ObjectNode se = obj();
            se.put("examId", "1");
            se.put("status", "submitted");
            repo.seed("session", 51 + i, se);
        }
    }

    @Test
    void 统计_出勤率四舍五入() {
        seedAnalyticsFixture(3, 2);
        Map<String, Object> out = service.analytics(1L);
        assertEquals(67L, out.get("attendRate"));
    }

    @Test
    void 统计_零名单出勤率为零() {
        seedAnalyticsFixture(0, 0);
        Map<String, Object> out = service.analytics(1L);
        assertEquals(0L, out.get("attendRate"));
    }
}
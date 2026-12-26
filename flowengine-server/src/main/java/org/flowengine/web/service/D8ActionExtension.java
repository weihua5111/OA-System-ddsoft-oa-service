package org.flowengine.web.service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.flowengine.system.service.D8CommunityActionPort;
import org.flowengine.system.service.D8ContentActionPort;
import org.flowengine.system.service.D8ExamActionPort;
import org.flowengine.system.service.D8KnowledgeActionPort;
import org.flowengine.system.service.D8QaActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * D8 治理域 18 条 Action 契约的执行器扩展（社区/内容/考试/知识/问答）：
 * 只做参数归一化并委派既有确定性领域服务 {@code D8*ActionPort}。
 *
 * <p>约束：
 * <ul>
 *   <li>权限、Schema、风险、HITL、幂等、审计与事件 Outbox 均由 Action Gateway 闸门统一承担；</li>
 *   <li>本类不写 SQL、不改业务表、不吞异常、不伪造成功，领域服务返回值原样透传；</li>
 *   <li>读动作返回 {@code LinkedHashMap} 包装（{@code items} 与 {@code count}）。</li>
 * </ul>
 */
@Component
public class D8ActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "d8.community.query", "d8.community.moderate", "d8.community.appeal", "d8.community.points.adjust",
            "d8.content.query", "d8.content.draft", "d8.content.review",
            "d8.exam.query", "d8.exam.grade.ai", "d8.exam.score.review", "d8.exam.cheat.flag",
            "d8.knowledge.query", "d8.knowledge.draft", "d8.knowledge.register", "d8.knowledge.expire",
            "d8.qa.duplicate.check", "d8.qa.draft", "d8.qa.adopt");

    private final ObjectProvider<D8CommunityActionPort> communityPort;
    private final ObjectProvider<D8ContentActionPort> contentPort;
    private final ObjectProvider<D8ExamActionPort> examPort;
    private final ObjectProvider<D8KnowledgeActionPort> knowledgePort;
    private final ObjectProvider<D8QaActionPort> qaPort;

    public D8ActionExtension(ObjectProvider<D8CommunityActionPort> communityPort,
                             ObjectProvider<D8ContentActionPort> contentPort,
                             ObjectProvider<D8ExamActionPort> examPort,
                             ObjectProvider<D8KnowledgeActionPort> knowledgePort,
                             ObjectProvider<D8QaActionPort> qaPort) {
        this.communityPort = communityPort;
        this.contentPort = contentPort;
        this.examPort = examPort;
        this.knowledgePort = knowledgePort;
        this.qaPort = qaPort;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        String code = actionCode;
        return switch (code) {
            case "d8.community.query" -> listResult(require(communityPort, "D8CommunityActionPort")
                    .query(reqText(code, a, "subjectType"), optText(a, "status")));
            case "d8.community.moderate" -> require(communityPort, "D8CommunityActionPort")
                    .moderate(reqText(code, a, "subjectType"), optLong(code, a, "subjectId"),
                            reqText(code, a, "decision"), optText(a, "reason"), requestKey(a));
            case "d8.community.appeal" -> require(communityPort, "D8CommunityActionPort")
                    .appeal(reqLong(code, a, "subjectId"), optText(a, "reason"), requestKey(a));
            case "d8.community.points.adjust" -> require(communityPort, "D8CommunityActionPort")
                    .adjustPoints(reqLong(code, a, "actorId"), reqInt(code, a, "pointsDelta"),
                            optText(a, "reason"), requestKey(a));
            case "d8.content.query" -> listResult(require(contentPort, "D8ContentActionPort")
                    .query(reqText(code, a, "contentType"), optText(a, "status"), optText(a, "columnCode")));
            case "d8.content.draft" -> require(contentPort, "D8ContentActionPort")
                    .draft(reqText(code, a, "contentType"), optText(a, "title"), optText(a, "summary"),
                            optText(a, "tags"), optText(a, "columnCode"), requestKey(a),
                            boolOrDefault(code, a, "aiOriginated", true));
            case "d8.content.review" -> require(contentPort, "D8ContentActionPort")
                    .review(reqLong(code, a, "id"), reqText(code, a, "decision"), optText(a, "auditNote"),
                            boolOrDefault(code, a, "aiOriginated", false));
            case "d8.exam.query" -> listResult(require(examPort, "D8ExamActionPort")
                    .query(reqLong(code, a, "examId"), optText(a, "status")));
            case "d8.exam.grade.ai" -> require(examPort, "D8ExamActionPort")
                    .aiGrade(reqLong(code, a, "examId"), optLong(code, a, "answerSheetId"),
                            optDecimal(code, a, "aiScore"), requestKey(a));
            case "d8.exam.score.review" -> require(examPort, "D8ExamActionPort")
                    .reviewScore(reqLong(code, a, "examId"), optLong(code, a, "answerSheetId"),
                            optDecimal(code, a, "humanScore"), boolOrDefault(code, a, "publish", false),
                            requestKey(a));
            case "d8.exam.cheat.flag" -> require(examPort, "D8ExamActionPort")
                    .flagCheat(reqLong(code, a, "examId"), optLong(code, a, "answerSheetId"),
                            optText(a, "reason"), requestKey(a));
            case "d8.knowledge.query" -> listResult(require(knowledgePort, "D8KnowledgeActionPort")
                    .query(reqText(code, a, "knowledgeType"), optText(a, "status"), optText(a, "keyword")));
            case "d8.knowledge.draft" -> require(knowledgePort, "D8KnowledgeActionPort")
                    .draft(reqText(code, a, "knowledgeType"), optText(a, "sourceId"), optText(a, "title"),
                            optText(a, "aiSummary"), requestKey(a));
            case "d8.knowledge.register" -> require(knowledgePort, "D8KnowledgeActionPort")
                    .register(reqText(code, a, "knowledgeType"), optText(a, "sourceId"),
                            optText(a, "sourceVersion"), optText(a, "visibility"), optText(a, "sourceTrace"),
                            requestKey(a));
            case "d8.knowledge.expire" -> require(knowledgePort, "D8KnowledgeActionPort")
                    .expire(reqLong(code, a, "id"), optText(a, "reason"), requestKey(a));
            case "d8.qa.duplicate.check" -> require(qaPort, "D8QaActionPort")
                    .duplicateCheck(reqLong(code, a, "questionId"), optText(a, "content"));
            case "d8.qa.draft" -> require(qaPort, "D8QaActionPort")
                    .draft(reqLong(code, a, "questionId"), optText(a, "content"), requestKey(a));
            case "d8.qa.adopt" -> require(qaPort, "D8QaActionPort")
                    .adopt(reqLong(code, a, "questionId"), optLong(code, a, "answerId"),
                            intOrDefault(code, a, "bountyPoints", 0), requestKey(a));
            default -> throw new IllegalArgumentException("[" + actionCode + "] 未支持的 D8 action");
        };
    }

    private static <T> T require(ObjectProvider<T> provider, String portName) {
        T port = provider == null ? null : provider.getIfAvailable();
        if (port == null) {
            throw new IllegalStateException("[D8_PORT_UNAVAILABLE] 领域端口未装配: " + portName);
        }
        return port;
    }

    private static Map<String, Object> listResult(List<?> items) {
        List<?> rows = items == null ? List.of() : items;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", rows);
        out.put("count", rows.size());
        return out;
    }

    private static boolean isMissing(Object v) {
        return v == null || (v instanceof String s && s.isBlank());
    }

    private static String optText(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (v == null) {
            return null;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private static String reqText(String actionCode, Map<String, Object> a, String key) {
        String s = optText(a, key);
        if (s == null) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return s;
    }

    private static Long optLong(String actionCode, Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[" + actionCode + "] 字段必须为数字: " + key, e);
        }
    }

    private static Long reqLong(String actionCode, Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return optLong(actionCode, a, key);
    }

    private static int intOrDefault(String actionCode, Map<String, Object> a, String key, int defaultValue) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return defaultValue;
        }
        return parseInt(actionCode, key, v);
    }

    private static int reqInt(String actionCode, Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            throw new IllegalArgumentException("[" + actionCode + "] 缺少必填参数: " + key);
        }
        return parseInt(actionCode, key, v);
    }

    private static int parseInt(String actionCode, String key, Object v) {
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[" + actionCode + "] 字段必须为数字: " + key, e);
        }
    }

    private static BigDecimal optDecimal(String actionCode, Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        try {
            if (v instanceof BigDecimal bd) {
                return bd;
            }
            if (v instanceof Number n) {
                return new BigDecimal(n.toString());
            }
            return new BigDecimal(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[" + actionCode + "] 字段必须为数字: " + key, e);
        }
    }

    private static boolean boolOrDefault(String actionCode, Map<String, Object> a, String key, boolean defaultValue) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return defaultValue;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof Number n) {
            int i = n.intValue();
            if (i == 1) {
                return true;
            }
            if (i == 0) {
                return false;
            }
        }
        String s = String.valueOf(v).trim();
        if ("true".equalsIgnoreCase(s) || "1".equals(s)) {
            return true;
        }
        if ("false".equalsIgnoreCase(s) || "0".equals(s)) {
            return false;
        }
        throw new IllegalArgumentException("[" + actionCode + "] 字段必须为布尔值: " + key);
    }

    private static String requestKey(Map<String, Object> a) {
        String key = optText(a, "requestKey");
        return key == null ? UUID.randomUUID().toString() : key;
    }
}

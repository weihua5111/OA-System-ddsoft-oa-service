package org.flowengine.web.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.flowengine.system.service.D2CollabTaskLifecycleActionPort;
import org.flowengine.system.service.D2ExamLearningActionPort;
import org.flowengine.system.service.D2FileAssetActionPort;
import org.flowengine.system.service.D2ImActionPort;
import org.flowengine.system.service.D2InfoContentActionPort;
import org.flowengine.system.service.D2MeetingActionPort;
import org.flowengine.system.service.D2NoticeActionPort;
import org.flowengine.system.service.D2PersonalSpaceActionPort;
import org.flowengine.system.service.D2QaCommunityActionPort;
import org.flowengine.system.service.D2RoomBookingActionPort;
import org.flowengine.system.service.D2ScheduleActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * D2 协同办公治理域 22 条 Action 契约（d2202.query/save ~ d2212.query/save）的执行器扩展：
 * 只做参数归一化并委派既有确定性领域服务 {@code D2*ActionPort} 的真实域方法。
 *
 * <p>约束：
 * <ul>
 *   <li>权限、Schema、风险、HITL、幂等、审计与事件 Outbox 均由 Action Gateway 闸门统一承担；</li>
 *   <li>本类不写 SQL、不改业务表、不吞异常、不伪造成功，领域服务返回值原样透传；</li>
 *   <li>query 动作返回 {@code LinkedHashMap} 包装（{@code items} 与 {@code count}）；</li>
 *   <li>save 动作调用各端口真实域方法（如 {@code createTask}/{@code bookRoom}），
 *       不使用通用 {@code save(bizKey, payloadJson, requestKey)}，避免缺字段在真实执行时失败。</li>
 * </ul>
 */
@Component
public class D2GovernanceActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "d2202.query", "d2202.save",
            "d2203.query", "d2203.save",
            "d2204.query", "d2204.save",
            "d2205.query", "d2205.save",
            "d2206.query", "d2206.save",
            "d2207.query", "d2207.save",
            "d2208.query", "d2208.save",
            "d2209.query", "d2209.save",
            "d2210.query", "d2210.save",
            "d2211.query", "d2211.save",
            "d2212.query", "d2212.save");

    private final ObjectProvider<D2CollabTaskLifecycleActionPort> collabTaskPort;
    private final ObjectProvider<D2PersonalSpaceActionPort> personalSpacePort;
    private final ObjectProvider<D2ScheduleActionPort> schedulePort;
    private final ObjectProvider<D2MeetingActionPort> meetingPort;
    private final ObjectProvider<D2RoomBookingActionPort> roomBookingPort;
    private final ObjectProvider<D2ImActionPort> imPort;
    private final ObjectProvider<D2NoticeActionPort> noticePort;
    private final ObjectProvider<D2FileAssetActionPort> fileAssetPort;
    private final ObjectProvider<D2InfoContentActionPort> infoContentPort;
    private final ObjectProvider<D2QaCommunityActionPort> qaCommunityPort;
    private final ObjectProvider<D2ExamLearningActionPort> examLearningPort;

    public D2GovernanceActionExtension(
            ObjectProvider<D2CollabTaskLifecycleActionPort> collabTaskPort,
            ObjectProvider<D2PersonalSpaceActionPort> personalSpacePort,
            ObjectProvider<D2ScheduleActionPort> schedulePort,
            ObjectProvider<D2MeetingActionPort> meetingPort,
            ObjectProvider<D2RoomBookingActionPort> roomBookingPort,
            ObjectProvider<D2ImActionPort> imPort,
            ObjectProvider<D2NoticeActionPort> noticePort,
            ObjectProvider<D2FileAssetActionPort> fileAssetPort,
            ObjectProvider<D2InfoContentActionPort> infoContentPort,
            ObjectProvider<D2QaCommunityActionPort> qaCommunityPort,
            ObjectProvider<D2ExamLearningActionPort> examLearningPort) {
        this.collabTaskPort = collabTaskPort;
        this.personalSpacePort = personalSpacePort;
        this.schedulePort = schedulePort;
        this.meetingPort = meetingPort;
        this.roomBookingPort = roomBookingPort;
        this.imPort = imPort;
        this.noticePort = noticePort;
        this.fileAssetPort = fileAssetPort;
        this.infoContentPort = infoContentPort;
        this.qaCommunityPort = qaCommunityPort;
        this.examLearningPort = examLearningPort;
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
            case "d2202.query" -> listResult(require(collabTaskPort, code, "D2CollabTaskLifecycleActionPort")
                    .query(optText(a, "status")));
            case "d2202.save" -> require(collabTaskPort, code, "D2CollabTaskLifecycleActionPort")
                    .createTask(reqText(code, a, "title"), optText(a, "description"), requestKey(a));
            case "d2203.query" -> listResult(require(personalSpacePort, code, "D2PersonalSpaceActionPort")
                    .query(optText(a, "status")));
            case "d2203.save" -> require(personalSpacePort, code, "D2PersonalSpaceActionPort")
                    .summary(requestKey(a));
            case "d2204.query" -> listResult(require(schedulePort, code, "D2ScheduleActionPort")
                    .query(optText(a, "status")));
            case "d2204.save" -> require(schedulePort, code, "D2ScheduleActionPort")
                    .createSchedule(reqText(code, a, "title"), reqText(code, a, "startAt"),
                            reqText(code, a, "endAt"), requestKey(a));
            case "d2205.query" -> listResult(require(meetingPort, code, "D2MeetingActionPort")
                    .query(optText(a, "status")));
            case "d2205.save" -> require(meetingPort, code, "D2MeetingActionPort")
                    .archiveMeeting(reqLong(code, a, "meetingId"), optText(a, "minutes"), requestKey(a));
            case "d2206.query" -> listResult(require(roomBookingPort, code, "D2RoomBookingActionPort")
                    .query(optText(a, "status")));
            case "d2206.save" -> require(roomBookingPort, code, "D2RoomBookingActionPort")
                    .bookRoom(reqText(code, a, "roomId"), reqText(code, a, "date"),
                            reqText(code, a, "startAt"), reqText(code, a, "endAt"), requestKey(a));
            case "d2207.query" -> listResult(require(imPort, code, "D2ImActionPort")
                    .query(optText(a, "status")));
            case "d2207.save" -> require(imPort, code, "D2ImActionPort")
                    .draftReply(reqText(code, a, "sessionId"), optText(a, "content"), requestKey(a));
            case "d2208.query" -> listResult(require(noticePort, code, "D2NoticeActionPort")
                    .query(optText(a, "status")));
            case "d2208.save" -> require(noticePort, code, "D2NoticeActionPort")
                    .publishPolicy(reqText(code, a, "title"), reqText(code, a, "version"),
                            optText(a, "content"), requestKey(a));
            case "d2209.query" -> listResult(require(fileAssetPort, code, "D2FileAssetActionPort")
                    .query(optText(a, "status")));
            case "d2209.save" -> require(fileAssetPort, code, "D2FileAssetActionPort")
                    .renameFile(reqLong(code, a, "fileId"), reqText(code, a, "newName"), requestKey(a));
            case "d2210.query" -> listResult(require(infoContentPort, code, "D2InfoContentActionPort")
                    .query(optText(a, "status")));
            case "d2210.save" -> require(infoContentPort, code, "D2InfoContentActionPort")
                    .aiDraft(reqText(code, a, "title"), reqText(code, a, "columnCode"),
                            optText(a, "content"), requestKey(a));
            case "d2211.query" -> listResult(require(qaCommunityPort, code, "D2QaCommunityActionPort")
                    .query(optText(a, "status")));
            case "d2211.save" -> require(qaCommunityPort, code, "D2QaCommunityActionPort")
                    .aiAnswer(reqText(code, a, "title"), reqText(code, a, "content"),
                            reqLong(code, a, "categoryId"), requestKey(a));
            case "d2212.query" -> listResult(require(examLearningPort, code, "D2ExamLearningActionPort")
                    .query(optText(a, "status")));
            case "d2212.save" -> require(examLearningPort, code, "D2ExamLearningActionPort")
                    .submitExam(reqLong(code, a, "sessionId"), requestKey(a));
            default -> throw new IllegalArgumentException("[" + actionCode + "] 未支持的 D2 action");
        };
    }

    private static <T> T require(ObjectProvider<T> provider, String actionCode, String portName) {
        T port = provider == null ? null : provider.getIfAvailable();
        if (port == null) {
            throw new IllegalStateException("[" + actionCode + "] 端口未装配: " + portName);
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

    private static String requestKey(Map<String, Object> a) {
        String key = optText(a, "requestKey");
        return key == null ? UUID.randomUUID().toString() : key;
    }
}

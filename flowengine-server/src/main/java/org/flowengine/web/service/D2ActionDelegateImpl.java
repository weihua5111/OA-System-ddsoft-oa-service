package org.flowengine.web.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.admin.application.home.service.HomePanelAppService;
import org.flowengine.admin.application.home.dto.SaveHomePanelRequest;
import org.flowengine.admin.application.oa.project.service.OaCalendarAppService;
import org.flowengine.admin.application.oa.project.dto.CalendarEventSaveRequest;
import org.flowengine.application.im.dto.ChatSessionDTO;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.service.ImMessageApplicationService;
import org.flowengine.application.im.service.ImSensitiveWordService;
import org.flowengine.application.im.service.ImSessionApplicationService;
import org.flowengine.answer.application.service.QuestionApplicationService;
import org.flowengine.answer.application.dto.QuestionPublishCmd;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.application.info.service.InfoArticleService;
import org.flowengine.community.application.info.dto.InfoArticleSaveDTO;
import org.flowengine.exam.application.ExamActionService;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.meeting.application.dto.ReservationCheckDTO;
import org.flowengine.meeting.application.dto.ReservationSaveDTO;
import org.flowengine.meeting.application.service.ArchiveAppService;
import org.flowengine.meeting.application.service.MeetingAppService;
import org.flowengine.meeting.application.service.ReservationAppService;
import org.flowengine.oaproject.task.application.service.CollabTaskActionService;
import org.flowengine.system.service.D2BusinessDelegate;
import org.flowengine.system.service.D2NoticeActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * D2 真双轨业务委派实现：所有 AI 动作委派到既有确定性领域服务，
 * 与传统入口共用同一套状态机、事务、权限与审计，不直写业务表。
 */
@Component
@RequiredArgsConstructor
public class D2ActionDelegateImpl implements D2BusinessDelegate {

    private final ObjectProvider<HomePanelAppService> homePanel;
    private final ObjectProvider<HomeDashboardAppService> homeDashboard;
    private final ObjectProvider<CollabTaskActionService> collabTask;
    private final ObjectProvider<OaCalendarAppService> calendar;
    private final ObjectProvider<MeetingAppService> meeting;
    private final ObjectProvider<ArchiveAppService> meetingArchive;
    private final ObjectProvider<ReservationAppService> reservation;
    private final ObjectProvider<ImMessageApplicationService> imMessage;
    private final ObjectProvider<ImSensitiveWordService> imSensitiveWord;
    // 20261227-chenweihua：未读/我未回复聚合需要读取当前用户会话列表（IM 领域服务，不直读业务表）
    private final ObjectProvider<ImSessionApplicationService> imSession;
    // notice.publish 现在委派到公告/制度策略链路（sys_d2_notice_policy），不再注入站内信/资讯服务。
    private final ObjectProvider<D2NoticeActionPort> noticePolicy;
    private final ObjectProvider<InfoArticleService> infoArticle;
    private final ObjectProvider<FeFileOperationService> fileOperation;
    private final ObjectProvider<QuestionApplicationService> question;
    private final ObjectProvider<ExamActionService> exam;
    /** 20261228：未读聚合按会话批量取最新消息，替代逐会话 getChatHistory 的 N+1 查询 */
    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public Map<String, Object> execute(String action, String tenantId, Long actorId, Map<String, Object> args) {
        Map<String, Object> a = args == null ? Map.of() : args;
        String userName = str(a.get("userName"), "员工" + actorId);
        return switch (action) {
            case "workbench.layout.save" -> savePanel(tenantId, actorId, a);
            case "workbench.layout.cards" -> ok(Map.of("cards", homeDashboard.getObject().getQuickAppList()));
            case "collab.task.create" -> collabTask.getObject().create(tenantId, actorId, userName,
                    str(a.get("title")), str(a.get("description")), num(a.get("priority")),
                    lng(a.get("ownerId")), null, lng(a.get("projectId")));
            case "collab.task.assign" -> collabTask.getObject().assign(tenantId, actorId, userName,
                    lng(a.get("taskId")), lng(a.get("executorId")), str(a.get("executorName")));
            case "collab.task.complete" -> collabTask.getObject().complete(tenantId, actorId, userName,
                    lng(a.get("taskId")));
            case "personal.items.summary" -> ok(Map.of("unread", homeDashboard.getObject().getUnreadCount(),
                    "messages", homeDashboard.getObject().getMessageList(null, 1, 20)));
            case "schedule.create" -> createCalendar(tenantId, actorId, a);
            case "schedule.list" -> ok(Map.of("events", calendar.getObject().listEvents(actorId, null)));
            case "meeting.archive" -> archiveMeeting(a);
            case "room.booking.create" -> bookRoom(a);
            case "room.booking.cancel" -> cancelRoom(a);
            case "im.draft" -> ok(Map.of("history", imMessage.getObject().getChatHistory(
                    str(a.get("sessionId")), "friend", null, 20)));
            // 20261226-chenweihua：AI 上下文与敏感校验复用既有 IM 领域服务，避免 AI 侧另建事实来源。
            case "im.context" -> imContext(a);
            case "im.sensitive.check" -> imSensitiveCheck(a);
            // 20261227-chenweihua：群聊未读 + @我 + 「我未回复」聚合，供 AI 工作台与摘要使用
            case "im.unread.aggregate" -> imUnreadAggregate(tenantId, actorId, a);
            // notice.publish 语义是公告/制度策略（D2NoticePolicy / sys_d2_notice_policy），
            // 不再写资讯文章；资讯文章发布能力保留为独立动作码 info.article.publish。
            case "notice.publish" -> saveNoticePolicy(a);
            case "info.article.publish" -> publishArticle(tenantId, actorId, userName, a);
            case "file.share" -> renameFile(tenantId, actorId, a);
            case "info.ai.draft" -> draftArticle(tenantId, actorId, userName, a);
            case "qa.ai.answer" -> publishQuestion(tenantId, actorId, userName, a);
            case "exam.submit" -> submitExam(a);
            default -> throw new ServiceException("[D2_DELEGATE_UNKNOWN] 未支持的委派动作: " + action);
        };
    }

    private Map<String, Object> savePanel(String tenantId, Long actorId, Map<String, Object> a) {
        SaveHomePanelRequest req = new SaveHomePanelRequest();
        req.setId(lng(a.get("panelId")));
        req.setPanelCode(str(a.get("viewMode"), "AI"));
        req.setPanelName(str(a.get("panelName"), "AI 视图"));
        req.setPanelConfig(str(a.get("cardsJson"), "[]"));
        req.setIsDefault(str(a.get("isDefault"), "0"));
        return ok(Map.of("panel", homePanel.getObject().saveHomePanel(req, String.valueOf(actorId))));
    }

    private Map<String, Object> createCalendar(String tenantId, Long actorId, Map<String, Object> a) {
        CalendarEventSaveRequest req = new CalendarEventSaveRequest();
        req.setTitle(str(a.get("title")));
        req.setStartTime(str(a.get("startAt")));
        req.setEndTime(str(a.get("endAt")));
        req.setContent(str(a.get("content")));
        return ok(Map.of("event", calendar.getObject().createEvent(actorId, req)));
    }

    private Map<String, Object> archiveMeeting(Map<String, Object> a) {
        Long id = lng(a.get("meetingId"));
        if (id == null) {
            throw new ServiceException("[D2_MEETING_ID_REQUIRED] 会议ID不能为空");
        }
        meetingArchive.getObject().archive(id);
        return ok(Map.of("meetingId", id, "status", "ARCHIVED"));
    }

    private Map<String, Object> bookRoom(Map<String, Object> a) {
        ReservationCheckDTO check = new ReservationCheckDTO(strLng(a.get("roomId")),
                str(a.get("date")), str(a.get("start")), str(a.get("end")), null);
        var available = reservation.getObject().check(check);
        ReservationSaveDTO save = new ReservationSaveDTO(null, strLng(a.get("roomId")),
                str(a.get("date")), str(a.get("start")), str(a.get("end")), str(a.get("title")),
                str(a.get("owner")), lng(a.get("ownerId")), null, null, str(a.get("requestKey")), null, null);
        return ok(Map.of("check", available, "reservation", reservation.getObject().save(save)));
    }

    private Map<String, Object> cancelRoom(Map<String, Object> a) {
        Long id = lng(a.get("bookingId"));
        if (id == null) {
            throw new ServiceException("[D2_BOOKING_ID_REQUIRED] 预约ID不能为空");
        }
        reservation.getObject().cancel(id);
        return ok(Map.of("bookingId", id, "status", "CANCELLED"));
    }

    /**
     * notice.publish 委派到公告/制度策略链路（D2-07-01）：
     * 由 D2NoticeActionService 按 docCode/biz_key + tenant_id 写入 sys_d2_notice_policy，
     * 规则与状态机在 Service，持久化在 Mapper。
     */
    private Map<String, Object> saveNoticePolicy(Map<String, Object> a) {
        Map<String, Object> policy = noticePolicy.getObject().applyPolicy(
                str(a.get("operation"), "PUBLISH"),
                str(a.get("bizKey")),
                str(a.get("title")),
                str(a.get("content")),
                str(a.get("payloadJson")),
                str(a.get("requestKey")));
        return ok(policy);
    }

    /** 独立动作码 info.article.publish：资讯文章发布，与公告策略 notice.publish 语义隔离。 */
    private Map<String, Object> publishArticle(String tenantId, Long actorId, String userName, Map<String, Object> a) {
        InfoArticleSaveDTO dto = new InfoArticleSaveDTO();
        dto.setArticleTitle(str(a.get("title")));
        dto.setArticleContent(str(a.get("content")));
        dto.setColumnId(str(a.get("docCode")));
        dto.setNeedAudit("1");
        Long id = infoArticle.getObject().publish(dto, String.valueOf(actorId), userName, null);
        return ok(Map.of("articleId", id, "status", "PENDING_AUDIT"));
    }

    private Map<String, Object> draftArticle(String tenantId, Long actorId, String userName, Map<String, Object> a) {
        InfoArticleSaveDTO dto = new InfoArticleSaveDTO();
        dto.setArticleTitle(str(a.get("title")));
        dto.setArticleContent(str(a.get("content")));
        dto.setColumnId(str(a.get("columnCode")));
        dto.setNeedAudit("1");
        Long id = infoArticle.getObject().publish(dto, String.valueOf(actorId), userName, null);
        return ok(Map.of("articleId", id, "status", "DRAFT"));
    }

    private Map<String, Object> renameFile(String tenantId, Long actorId, Map<String, Object> a) {
        Long fileId = lng(a.get("fileId"));
        String newName = str(a.get("newName"));
        if (fileId == null || newName == null || newName.isBlank()) {
            throw new ServiceException("[D2_FILE_RENAME_REQUIRED] 文件ID与新名称不能为空");
        }
        boolean done = fileOperation.getObject().renameFile(fileId, newName, String.valueOf(actorId));
        return ok(Map.of("fileId", fileId, "renamed", done));
    }

    private Map<String, Object> publishQuestion(String tenantId, Long actorId, String userName, Map<String, Object> a) {
        QuestionPublishCmd cmd = new QuestionPublishCmd();
        cmd.setTitle(str(a.get("title")));
        cmd.setContent(str(a.get("content")));
        cmd.setCategoryId(lng(a.get("categoryId")));
        Long id = question.getObject().publish(cmd, actorId, userName);
        return ok(Map.of("questionId", id, "status", "PUBLISHED"));
    }

    private Map<String, Object> submitExam(Map<String, Object> a) {
        Long sessionId = lng(a.get("sessionId"));
        if (sessionId == null) {
            throw new ServiceException("[D2_EXAM_SESSION_REQUIRED] 考试会话ID不能为空");
        }
        return exam.getObject().submit(sessionId, Boolean.TRUE.equals(a.get("forced")));
    }

    private Map<String, Object> imContext(Map<String, Object> a) {
        String sessionId = str(a.get("sessionId"));
        if (sessionId == null || sessionId.isBlank()) {
            throw new ServiceException("[D2_IM_SESSION_REQUIRED] 会话ID不能为空");
        }
        String type = "group".equals(str(a.get("sessionType"))) ? "group" : "friend";
        Integer limit = num(a.get("limit"));
        int size = limit == null || limit < 1 ? 20 : Math.min(limit, 50);
        List<Map<String, Object>> rows = new java.util.ArrayList<>();
        for (var msg : imMessage.getObject().getChatHistory(sessionId, type, null, size)) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("msgId", msg.getMsgId());
            row.put("fromId", msg.getFromId());
            row.put("fromUsername", msg.getFromUsername());
            row.put("toUserId", msg.getToUserId());
            row.put("content", msg.getContent());
            row.put("contentType", msg.getContentType());
            row.put("sendTime", msg.getSendTime());
            row.put("timestamp", msg.getTimestamp());
            row.put("isWithdrawn", msg.getIsWithdrawn());
            rows.add(row);
        }
        return ok(Map.of("messages", rows));
    }

    /**
     * 20261227-chenweihua：群聊/单聊未读与「我未回复」聚合。
     * 事实来源：ImSessionApplicationService.findListLayimUser（当前登录用户的会话列表与未读/@我）
     *          + im_message 批量 SQL（扫描范围内每个会话最新一条未撤回消息）。
     * 只读当前用户自己的会话，不写库、不跨用户；批量读取失败退化为会话快照，不中断整体聚合。
     * 20261228 修复：
     * 1) 原实现逐会话调 getChatHistory（30 个会话 = 30+ 条 SQL 且含群成员校验），未读聚合 P95 达 10s；
     *    改为 DISTINCT ON (session_id) 单条批量 SQL 取最新消息（命中 idx_im_message_session_send_time）；
     * 2) 原实现从 send_time DESC 的历史列表尾部（最旧）开始扫描，lastMessage/lastFromName/waitingReply
     *    实际取到最旧消息且与注释意图相反；现直接以最新一条未撤回消息判定「最后一条是否来自对方」；
     * 3) 保留既有口径：租户隔离、会话 clear_time 之前的消息不计、群会话要求当前用户仍是群成员
     *    （非成员退化为会话快照，与原先群成员校验抛错后被吞掉的行为一致）。
     */
    private Map<String, Object> imUnreadAggregate(String tenantId, Long actorId, Map<String, Object> a) {
        Integer limitArg = num(a.get("limit"));
        int limit = limitArg == null || limitArg < 1 ? 20 : Math.min(limitArg, 50);
        String me = actorId == null ? null : String.valueOf(actorId);
        List<ChatSessionDTO> rawSessions = imSession.getObject().findListLayimUser();
        List<ChatSessionDTO> sessions = rawSessions == null ? new ArrayList<>() : new ArrayList<>(rawSessions);
        // 最近活跃的会话优先；扫描上限至少 30 个，避免大量免打扰会话拖慢聚合
        int scan = Math.min(sessions.size(), Math.max(limit, 30));
        if (!sessions.isEmpty()) {
            sessions.sort(Comparator.comparing(ChatSessionDTO::getLastChatTime,
                    Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder())));
        }
        List<ChatSessionDTO> scanned = new ArrayList<>();
        List<String> friendIds = new ArrayList<>();
        List<String> groupIds = new ArrayList<>();
        for (int i = 0; i < scan; i++) {
            ChatSessionDTO session = sessions.get(i);
            String sid = session == null ? null : session.getSessionId();
            if (sid == null || sid.isBlank()) {
                continue;
            }
            scanned.add(session);
            if ("group".equalsIgnoreCase(session.getType())) {
                groupIds.add(sid);
            } else {
                friendIds.add(sid);
            }
        }
        Map<String, LatestMessage> latestBySession = loadLatestMessages(tenantId, me, actorId, friendIds, groupIds);
        List<Map<String, Object>> active = new ArrayList<>();
        int unreadSessions = 0;
        int totalUnread = 0;
        int totalMention = 0;
        int waitingReplyCount = 0;
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (ChatSessionDTO session : scanned) {
            String sid = session.getSessionId();
            String type = "group".equalsIgnoreCase(session.getType()) ? "group" : "friend";
            int unread = Math.max(session.getUnRead(), 0);
            int mention = Math.max(session.getMentionUnread(), 0);
            if (unread > 0) {
                unreadSessions++;
            }
            totalUnread += unread;
            totalMention += mention;
            boolean waitingReply = false;
            String lastMessage = session.getLastMessageContent();
            String lastFromName = null;
            LocalDateTime lastTime = session.getLastChatTime();
            LatestMessage latest = latestBySession.get(sid);
            if (latest != null) {
                // 最新一条未撤回消息即会话最后一条消息：发送者是当前用户=已回复，是对方=我未回复
                lastMessage = latest.content() != null && !latest.content().isBlank()
                        ? latest.content() : "[非文本消息]";
                lastFromName = firstNonBlank(latest.fromUserName(), latest.fromId());
                if (latest.sendTime() != null) {
                    lastTime = latest.sendTime();
                }
                if (latest.fromId() != null && !latest.fromId().isBlank() && me != null) {
                    waitingReply = !me.equals(latest.fromId());
                }
            }
            if (waitingReply) {
                waitingReplyCount++;
            }
            if (unread <= 0 && mention <= 0 && !waitingReply) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("sessionId", sid);
            row.put("id", session.getId());
            row.put("name", firstNonBlank(session.getToUserName(), session.getUserName(), sid));
            row.put("type", type);
            row.put("unread", unread);
            row.put("mentionUnread", mention);
            row.put("waitingReply", waitingReply);
            row.put("lastMessage", trimText(lastMessage, 120));
            row.put("lastFromName", lastFromName);
            row.put("lastChatTime", lastTime == null ? null : formatter.format(lastTime));
            row.put("notDisturb", session.isNotDisturb());
            active.add(row);
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < active.size() && i < limit; i++) {
            rows.add(active.get(i));
        }
        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("scanned", scan);
        totals.put("unreadSessions", unreadSessions);
        totals.put("totalUnread", totalUnread);
        totals.put("totalMention", totalMention);
        totals.put("waitingReply", waitingReplyCount);
        totals.put("activeSessions", active.size());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sessions", rows);
        out.put("totals", totals);
        return ok(out);
    }

    /**
     * 批量读取扫描范围内会话的最新一条未撤回消息（2 条 SQL：群成员过滤 + DISTINCT ON 取最新消息）。
     * 口径与 ImMessageMapper：del_flag='0'、租户隔离、会话 clear_time 之前的消息不计、群会话仅成员可见。
     */
    private Map<String, LatestMessage> loadLatestMessages(String tenantId, String me, Long actorId,
                                                          List<String> friendIds, List<String> groupIds) {
        if (friendIds.isEmpty() && groupIds.isEmpty()) {
            return Map.of();
        }
        try {
            Set<String> memberGroupIds = new HashSet<>();
            if (!groupIds.isEmpty()) {
                Map<String, Object> gp = new HashMap<>();
                gp.put("uid", actorId);
                gp.put("gids", groupIds);
                memberGroupIds.addAll(jdbc.queryForList(
                        "SELECT DISTINCT gm.group_id FROM im_group_member gm"
                                + " WHERE gm.del_flag = '0' AND gm.user_id = :uid AND gm.group_id IN (:gids)",
                        gp, String.class));
            }
            List<String> queryIds = new ArrayList<>(friendIds);
            for (String sid : groupIds) {
                if (memberGroupIds.contains(sid)) {
                    queryIds.add(sid);
                }
            }
            if (queryIds.isEmpty()) {
                return Map.of();
            }
            Map<String, Object> params = new HashMap<>();
            params.put("ids", queryIds);
            params.put("tenantId", tenantId == null ? "" : tenantId);
            params.put("me", me == null ? "" : me);
            String sql = "SELECT t.session_id, t.from_user_id, t.from_user_name, t.content, t.send_time FROM ("
                    + " SELECT DISTINCT ON (m.session_id) m.session_id, m.from_user_id, m.from_user_name,"
                    + "        m.content, m.send_time"
                    + " FROM im_message m"
                    + " WHERE m.session_id IN (:ids) AND m.tenant_id = :tenantId"
                    + "   AND m.del_flag = '0' AND m.withdraw_time IS NULL"
                    + " ORDER BY m.session_id, m.send_time DESC NULLS LAST, m.id DESC"
                    + ") t WHERE NOT EXISTS ("
                    + " SELECT 1 FROM im_session cs WHERE cs.del_flag = '0' AND cs.clear_time IS NOT NULL"
                    + "   AND cs.owner_id = :me AND t.send_time <= cs.clear_time"
                    + "   AND (cs.group_id = t.session_id"
                    + "        OR t.session_id = cs.owner_id || '_' || cs.target_user_id"
                    + "        OR t.session_id = cs.target_user_id || '_' || cs.owner_id))";
            Map<String, LatestMessage> out = new HashMap<>();
            jdbc.query(sql, params, rs -> {
                String sid = rs.getString("session_id");
                long fromRaw = rs.getLong("from_user_id");
                String fromId = rs.wasNull() ? null : String.valueOf(fromRaw);
                java.sql.Timestamp ts = rs.getTimestamp("send_time");
                out.put(sid, new LatestMessage(fromId, rs.getString("from_user_name"),
                        rs.getString("content"), ts == null ? null : ts.toLocalDateTime()));
            });
            return out;
        } catch (Exception ex) {
            // 批量读取失败退化为会话快照（waitingReply=false），不中断整体聚合
            return Map.of();
        }
    }

    /** 会话最新一条未撤回消息（仅聚合判定所需字段） */
    private record LatestMessage(String fromId, String fromUserName, String content, LocalDateTime sendTime) {
    }

    private static String firstNonBlank(String... values) {
        if (values != null) {
            for (String value : values) {
                if (value != null && !value.isBlank()) {
                    return value;
                }
            }
        }
        return "";
    }

    private static String trimText(String value, int max) {
        if (value == null) {
            return "";
        }
        String oneLine = value.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= max ? oneLine : oneLine.substring(0, max) + "…";
    }

    private Map<String, Object> imSensitiveCheck(Map<String, Object> a) {
        String content = str(a.get("content"));
        boolean sensitive = imSensitiveWord.getObject().containsSensitiveWord(content);
        return ok(Map.of("sensitive", sensitive));
    }

    private static Map<String, Object> ok(Map<String, Object> body) {
        Map<String, Object> out = new LinkedHashMap<>(body);
        out.put("success", true);
        return out;
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static String str(Object o, String def) {
        return o == null || String.valueOf(o).isBlank() ? def : String.valueOf(o);
    }

    private static Integer num(Object o) {
        return o == null ? null : (o instanceof Number n ? n.intValue() : Integer.valueOf(String.valueOf(o)));
    }

    private static Long lng(Object o) {
        return o == null ? null : (o instanceof Number n ? n.longValue() : Long.valueOf(String.valueOf(o)));
    }

    private static Long strLng(Object o) {
        return lng(o);
    }
}

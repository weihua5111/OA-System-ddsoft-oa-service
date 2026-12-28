package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.ImAiAuditLog;
import org.flowengine.system.domain.ImAiDigest;
import org.flowengine.system.domain.ImAiDigestSub;
import org.flowengine.system.domain.ImAiTakeoverRule;
import org.flowengine.system.domain.ImAiTodo;
import org.flowengine.system.mapper.ImAiAuditLogMapper;
import org.flowengine.system.mapper.ImAiDigestMapper;
import org.flowengine.system.mapper.ImAiDigestSubMapper;
import org.flowengine.system.mapper.ImAiTakeoverRuleMapper;
import org.flowengine.system.mapper.ImAiTodoMapper;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * IM AI 工作台服务：待办落库/转日程、群聊未读与「我未回复」聚合、未读/定时摘要、托管规则与审计查询。
 * 20261227-chenweihua：
 * 1) 所有对外动作先过权限与租户闸门（D2ActionSupport），写操作全部按当前用户隔离；
 * 2) 待办转日程经 D2BusinessDelegate 委派 schedule.create，与手工日程共用同一确定性领域服务；
 * 3) 未读与「我未回复」事实来自 IM 领域服务（im.unread.aggregate 委派），AI 侧不直读业务表；
 * 4) 模型只在摘要场景做润色，模型不可用时回落规则摘要；全程不产生自动发送消息。
 */
@Service
@RequiredArgsConstructor
public class ImAiWorkspaceService {

    private static final String PERM = "portal:layout:query";
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter FLEX_DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm[:ss]");
    /** 与 im.todo.persist.input.json maxLength 及 im_ai_todo.content varchar(1000) 对齐 */
    private static final int MAX_TODO_LENGTH = 1000;
    private static final int MAX_SESSION_NAME = 200;
    private static final int MAX_RULE_KEYWORD = 50;
    /** 未读摘要提示词：强调只基于事实、不自动发送 */
    private static final String DIGEST_SYSTEM_PROMPT = """
            你是企业 OA 的 IM 未读摘要助手。请根据给定的未读与待回复会话事实，用中文输出不超过 5 行的要点摘要，按紧急程度排序（有人@我、我未回复优先）。
            要求：只基于给定事实，不编造人名、时间或结论；不要输出 Markdown 表格或代码块；不要建议或执行自动发送消息。""";
    private static final List<String> RULE_ACTIONS = List.of("REMIND");

    private final D2ActionSupport support;
    private final ImAiAuditGuard guard;
    private final ImAiTextGenerator textGenerator;
    private final ImAiTodoMapper todoMapper;
    private final ImAiTakeoverRuleMapper ruleMapper;
    private final ImAiDigestSubMapper digestSubMapper;
    private final ImAiDigestMapper digestMapper;
    private final ImAiAuditLogMapper auditLogMapper;

    // ============================ 待办落库 / 转日程 ============================

    /** 待办落库：同会话同内容在未完成状态下幂等返回既有记录，避免重复点击产生多条待办 */
    public Map<String, Object> todoPersist(Map<String, Object> body) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        String sessionId = trimToNull(str(body.get("sessionId")));
        if (sessionId == null) {
            throw new ServiceException("[IM_AI_SESSION_REQUIRED] 会话ID不能为空");
        }
        String content = trimToNull(str(body.get("content")));
        if (content == null) {
            throw new ServiceException("[IM_AI_TODO_CONTENT_REQUIRED] 待办内容不能为空");
        }
        if (content.length() > MAX_TODO_LENGTH) {
            content = content.substring(0, MAX_TODO_LENGTH);
        }
        String sessionType = "group".equalsIgnoreCase(str(body.get("sessionType"))) ? "group" : "friend";
        String sessionName = trimToNull(str(body.get("sessionName")));
        if (sessionName != null && sessionName.length() > MAX_SESSION_NAME) {
            sessionName = sessionName.substring(0, MAX_SESSION_NAME);
        }
        ImAiTodo existing = todoMapper.selectOne(new LambdaQueryWrapper<ImAiTodo>()
                .eq(ImAiTodo::getTenantId, tenantId)
                .eq(ImAiTodo::getUserId, actorId)
                .eq(ImAiTodo::getSessionId, sessionId)
                .eq(ImAiTodo::getContent, content)
                .in(ImAiTodo::getStatus, List.of("PENDING", "SCHEDULED"))
                .last("LIMIT 1"));
        if (existing != null) {
            guard.record(tenantId, actorId, "im.ai.todo.persist", sessionId, sessionType, false,
                    System.currentTimeMillis() - start, "duplicate=true");
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", true);
            out.put("duplicate", true);
            out.put("todo", viewTodo(existing));
            return decorate(out, todoWriteRefs(), true, null);
        }
        LocalDateTime now = LocalDateTime.now();
        ImAiTodo row = new ImAiTodo();
        row.setTenantId(tenantId);
        row.setUserId(actorId);
        row.setSessionId(sessionId);
        row.setSessionType(sessionType);
        row.setSessionName(sessionName);
        row.setContent(content);
        row.setStatus("PENDING");
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        todoMapper.insert(row);
        guard.record(tenantId, actorId, "im.ai.todo.persist", sessionId, sessionType, false,
                System.currentTimeMillis() - start, "todoId=" + row.getId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("duplicate", false);
        out.put("todo", viewTodo(row));
        return decorate(out, todoWriteRefs(), true, null);
    }

    /** 查询当前用户已落库待办列表（可按会话、状态过滤） */
    public Map<String, Object> todoList(String sessionId, String status, Integer limit) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        LambdaQueryWrapper<ImAiTodo> qw = new LambdaQueryWrapper<ImAiTodo>()
                .eq(ImAiTodo::getTenantId, tenantId)
                .eq(ImAiTodo::getUserId, actorId)
                .orderByDesc(ImAiTodo::getCreatedAt)
                .last("LIMIT " + clamp(limit, 100, 200));
        if (trimToNull(sessionId) != null) {
            qw.eq(ImAiTodo::getSessionId, sessionId.trim());
        }
        if (trimToNull(status) != null) {
            qw.eq(ImAiTodo::getStatus, status.trim().toUpperCase());
        }
        List<Map<String, Object>> items = new ArrayList<>();
        for (ImAiTodo row : todoMapper.selectList(qw)) {
            items.add(viewTodo(row));
        }
        guard.record(tenantId, actorId, "im.ai.todo.list", trimToNull(sessionId), null, false,
                System.currentTimeMillis() - start, "count=" + items.size());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("items", items);
        out.put("count", items.size());
        return decorate(out, todoReadRefs(), !items.isEmpty(),
                items.isEmpty() ? "暂无已落库待办，可在会话中让 AI 提取待办后落库" : null);
    }

    /** 标记待办完成（仅本人） */
    public Map<String, Object> todoComplete(Long id) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        ImAiTodo row = requireOwnedTodo(tenantId, actorId, id);
        if (!"DONE".equals(row.getStatus())) {
            todoMapper.update(null, new LambdaUpdateWrapper<ImAiTodo>()
                    .eq(ImAiTodo::getId, row.getId())
                    .eq(ImAiTodo::getTenantId, tenantId)
                    .eq(ImAiTodo::getUserId, actorId)
                    .set(ImAiTodo::getStatus, "DONE")
                    .set(ImAiTodo::getUpdatedAt, LocalDateTime.now()));
            row.setStatus("DONE");
        }
        guard.record(tenantId, actorId, "im.ai.todo.complete", row.getSessionId(), row.getSessionType(), false,
                System.currentTimeMillis() - start, "todoId=" + row.getId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("todo", viewTodo(row));
        return decorate(out, todoWriteRefs(), true, null);
    }

    /** 删除待办（仅本人） */
    public Map<String, Object> todoRemove(Long id) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        ImAiTodo row = requireOwnedTodo(tenantId, actorId, id);
        int deleted = todoMapper.delete(new LambdaQueryWrapper<ImAiTodo>()
                .eq(ImAiTodo::getId, row.getId())
                .eq(ImAiTodo::getTenantId, tenantId)
                .eq(ImAiTodo::getUserId, actorId));
        guard.record(tenantId, actorId, "im.ai.todo.remove", row.getSessionId(), row.getSessionType(), false,
                System.currentTimeMillis() - start, "todoId=" + row.getId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("deleted", deleted);
        return decorate(out, todoWriteRefs(), deleted > 0, deleted > 0 ? null : "待办不存在或已删除");
    }

    /**
     * 待办转日程：委派 schedule.create 写入个人日历，并在待办上绑定日程 ID 置为 SCHEDULED。
     * 重复调用幂等返回已绑定日程；默认开始时间为下一个整点后 1 小时，持续 1 小时。
     */
    public Map<String, Object> todoToSchedule(Map<String, Object> body) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        Long id = lng(body.get("id"));
        if (id == null) {
            throw new ServiceException("[IM_AI_TODO_ID_REQUIRED] 待办ID不能为空");
        }
        ImAiTodo row = requireOwnedTodo(tenantId, actorId, id);
        if (row.getCalendarEventId() != null && !row.getCalendarEventId().isBlank()) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("success", true);
            out.put("duplicate", true);
            out.put("todo", viewTodo(row));
            return decorate(out, todoWriteRefs(), true, null);
        }
        LocalDateTime startTime = parseDateTime(str(body.get("startAt")));
        if (startTime == null) {
            startTime = LocalDateTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0);
        }
        LocalDateTime endTime = parseDateTime(str(body.get("endAt")));
        if (endTime == null || !endTime.isAfter(startTime)) {
            endTime = startTime.plusHours(1);
        }
        String title = row.getContent().length() > 100 ? row.getContent().substring(0, 100) : row.getContent();
        String sourceName = trimToNull(row.getSessionName());
        String content = "来源：IM 会话「" + (sourceName == null ? row.getSessionId() : sourceName) + "」的 AI 待办";
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("title", title);
        args.put("content", content.length() > 500 ? content.substring(0, 500) : content);
        args.put("startAt", DATETIME.format(startTime));
        args.put("endAt", DATETIME.format(endTime));
        Map<String, Object> delegated;
        try {
            delegated = support.delegate("schedule.create", tenantId, actorId, args);
        } catch (Exception ex) {
            // 失败也留审计，便于排查日程服务不可用或参数被拒
            guard.record(tenantId, actorId, "im.ai.todo.to-schedule", row.getSessionId(), row.getSessionType(),
                    true, System.currentTimeMillis() - start, "todoId=" + row.getId() + ", error=" + ex.getMessage());
            throw ex;
        }
        String eventId = extractEventId(delegated == null ? null : delegated.get("event"));
        todoMapper.update(null, new LambdaUpdateWrapper<ImAiTodo>()
                .eq(ImAiTodo::getId, row.getId())
                .eq(ImAiTodo::getTenantId, tenantId)
                .eq(ImAiTodo::getUserId, actorId)
                .set(ImAiTodo::getStatus, "SCHEDULED")
                .set(ImAiTodo::getCalendarEventId, eventId)
                .set(ImAiTodo::getScheduleStartTime, startTime)
                .set(ImAiTodo::getScheduleEndTime, endTime)
                .set(ImAiTodo::getUpdatedAt, LocalDateTime.now()));
        row.setStatus("SCHEDULED");
        row.setCalendarEventId(eventId);
        row.setScheduleStartTime(startTime);
        row.setScheduleEndTime(endTime);
        guard.record(tenantId, actorId, "im.ai.todo.to-schedule", row.getSessionId(), row.getSessionType(), false,
                System.currentTimeMillis() - start, "todoId=" + row.getId() + ", eventId=" + eventId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("duplicate", false);
        out.put("todo", viewTodo(row));
        return decorate(out, todoWriteRefs(), true, null);
    }

    // ============================ 未读与「我未回复」聚合 ============================

    /** 群聊未读 + @我 + 我未回复聚合，并叠加当前用户的托管关键词规则提醒 */
    public Map<String, Object> unreadAggregate(Integer limit) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        Map<String, Object> out = aggregateInternal(tenantId, actorId, clamp(limit, 20, 50));
        guard.record(tenantId, actorId, "im.ai.unread.aggregate", null, null, false,
                System.currentTimeMillis() - start, "active=" + out.get("totals"));
        List<Map<String, Object>> sessions = rows(out.get("sessions"));
        out.put("items", out.get("sessions"));
        out.put("count", sessions.size());
        return decorate(out, unreadRefs(), !sessions.isEmpty(),
                sessions.isEmpty() ? "当前没有未读或待回复的会话" : null);
    }

    /**
     * 未读/待回复摘要：优先用真实模型生成要点（模型不可用/关闭时回落规则摘要）。
     * 20261227-chenweihua：模型只做摘要润色，不读取额外会话、不产生草稿与发送动作。
     */
    public Map<String, Object> digest(Map<String, Object> body) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        boolean useModel = !Boolean.FALSE.equals(bool(body.get("useModel"), true));
        int limit = clamp(num(body.get("limit")), 20, 50);
        Map<String, Object> out = digestInternal(tenantId, actorId, useModel, limit, start);
        guard.record(tenantId, actorId, "im.ai.digest", null, null, Boolean.TRUE.equals(out.get("degraded")),
                System.currentTimeMillis() - start,
                "useModel=" + useModel + ", modelUsed=" + out.get("modelUsed"));
        List<Map<String, Object>> sessions = rows(out.get("sessions"));
        return decorate(out, digestRefs(), !sessions.isEmpty(),
                sessions.isEmpty() ? "当前没有未读或待回复的会话，暂无摘要" : null);
    }

    /** 定时摘要配置（每人一条，默认关闭、9 点） */
    public Map<String, Object> digestSubGet() {
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        ImAiDigestSub sub = digestSubMapper.selectById(actorId);
        boolean found = sub != null && tenantId.equals(sub.getTenantId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        boolean enabled = found && sub.getEnabled() != null && sub.getEnabled() == 1;
        out.put("enabled", enabled);
        out.put("runHour", sub == null || sub.getRunHour() == null ? 9 : sub.getRunHour());
        out.put("lastRunDate", sub == null || sub.getLastRunDate() == null ? null : sub.getLastRunDate().toString());
        return decorate(out, digestSubRefs(), found,
                found ? null : "尚未保存定时摘要配置，当前展示默认值（关闭、9 点）");
    }

    /** 保存定时摘要配置 */
    public Map<String, Object> digestSubSave(Map<String, Object> body) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        boolean enabled = bool(body.get("enabled"), false);
        Integer runHourArg = num(body.get("runHour"));
        // 0 点也是合法摘要时间，这里不做 clamp 的下限 1 限制
        int runHour = runHourArg == null ? 9 : Math.max(0, Math.min(runHourArg, 23));
        LocalDateTime now = LocalDateTime.now();
        ImAiDigestSub existing = digestSubMapper.selectById(actorId);
        if (existing == null || !tenantId.equals(existing.getTenantId())) {
            ImAiDigestSub row = new ImAiDigestSub();
            row.setUserId(actorId);
            row.setTenantId(tenantId);
            row.setEnabled(enabled ? 1 : 0);
            row.setRunHour(runHour);
            row.setUpdatedAt(now);
            digestSubMapper.insert(row);
        } else {
            digestSubMapper.update(null, new LambdaUpdateWrapper<ImAiDigestSub>()
                    .eq(ImAiDigestSub::getUserId, actorId)
                    .eq(ImAiDigestSub::getTenantId, tenantId)
                    .set(ImAiDigestSub::getEnabled, enabled ? 1 : 0)
                    .set(ImAiDigestSub::getRunHour, runHour)
                    .set(ImAiDigestSub::getUpdatedAt, now));
        }
        guard.record(tenantId, actorId, "im.ai.digest.subscribe", null, null, false,
                System.currentTimeMillis() - start, "enabled=" + enabled + ", runHour=" + runHour);
        return digestSubGet();
    }

    /** 定时摘要历史（最近若干天） */
    public Map<String, Object> digestHistory(Integer limit) {
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        List<ImAiDigest> rows = digestMapper.selectList(new LambdaQueryWrapper<ImAiDigest>()
                .eq(ImAiDigest::getTenantId, tenantId)
                .eq(ImAiDigest::getUserId, actorId)
                .orderByDesc(ImAiDigest::getDigestDate)
                .orderByDesc(ImAiDigest::getId)
                .last("LIMIT " + clamp(limit, 10, 30)));
        List<Map<String, Object>> items = new ArrayList<>();
        for (ImAiDigest row : rows) {
            items.add(viewDigest(row));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("items", items);
        out.put("count", items.size());
        return decorate(out, digestHistoryRefs(), !items.isEmpty(),
                items.isEmpty() ? "暂无定时摘要历史" : null);
    }

    /**
     * 定时摘要触发检查（惰性触发）。
     * 20261227-chenweihua：后台线程没有登录态，IM 领域服务无法读取个人会话；
     * 因此在用户打开 AI 工作台时按订阅时间检查是否到期，到期即生成当天摘要并落库，结果按天幂等。
     */
    public Map<String, Object> digestCheck() {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("due", false);
        out.put("success", true);
        ImAiDigestSub sub = digestSubMapper.selectById(actorId);
        if (sub == null || !tenantId.equals(sub.getTenantId())
                || sub.getEnabled() == null || sub.getEnabled() != 1) {
            // 未到期/未开启等提前返回分支同样留审计，保证 COMMAND L1 每次调用都可追溯
            guard.record(tenantId, actorId, "im.ai.digest.check", null, null, false,
                    System.currentTimeMillis() - start, "due=false, reason=subscription_disabled");
            return decorate(out, digestCheckRefs(), false, "未开启定时摘要，可在摘要设置中开启");
        }
        int runHour = sub.getRunHour() == null ? 9 : sub.getRunHour();
        LocalDate today = LocalDate.now();
        if (LocalDateTime.now().getHour() < runHour
                || (sub.getLastRunDate() != null && !sub.getLastRunDate().isBefore(today))) {
            guard.record(tenantId, actorId, "im.ai.digest.check", null, null, false,
                    System.currentTimeMillis() - start, "due=false, reason=not_due_or_already_generated");
            return decorate(out, digestCheckRefs(), false, "定时摘要未到订阅时间或今日已生成");
        }
        ImAiDigest existing = digestMapper.selectOne(new LambdaQueryWrapper<ImAiDigest>()
                .eq(ImAiDigest::getTenantId, tenantId)
                .eq(ImAiDigest::getUserId, actorId)
                .eq(ImAiDigest::getDigestDate, today)
                .last("LIMIT 1"));
        if (existing != null) {
            markDigestRan(tenantId, actorId, today);
            guard.record(tenantId, actorId, "im.ai.digest.check", null, null, false,
                    System.currentTimeMillis() - start, "due=false, reason=today_generated");
            out.put("digest", viewDigest(existing));
            return decorate(out, digestCheckRefs(), true, null);
        }
        Map<String, Object> digest = digestInternal(tenantId, actorId, true, 20, start);
        ImAiDigest row = new ImAiDigest();
        row.setTenantId(tenantId);
        row.setUserId(actorId);
        row.setDigestDate(today);
        row.setContent(str(digest.get("digestText")));
        row.setCreatedAt(LocalDateTime.now());
        digestMapper.insert(row);
        markDigestRan(tenantId, actorId, today);
        guard.record(tenantId, actorId, "im.ai.digest.scheduled", null, null,
                Boolean.TRUE.equals(digest.get("degraded")), System.currentTimeMillis() - start,
                "modelUsed=" + digest.get("modelUsed"));
        out.put("due", true);
        out.put("digest", viewDigest(row));
        out.put("modelUsed", digest.get("modelUsed"));
        return decorate(out, digestCheckRefs(), true, null);
    }

    // ============================ 托管规则引擎 ============================

    /** 查询当前用户托管关键词规则 */
    public Map<String, Object> ruleList() {
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        List<ImAiTakeoverRule> rows = ruleMapper.selectList(new LambdaQueryWrapper<ImAiTakeoverRule>()
                .eq(ImAiTakeoverRule::getTenantId, tenantId)
                .eq(ImAiTakeoverRule::getUserId, actorId)
                .orderByAsc(ImAiTakeoverRule::getId));
        List<Map<String, Object>> items = new ArrayList<>();
        for (ImAiTakeoverRule row : rows) {
            items.add(viewRule(row));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("items", items);
        out.put("count", items.size());
        return decorate(out, ruleReadRefs(), !items.isEmpty(),
                items.isEmpty() ? "暂无托管关键词规则，可添加关键词由 AI 提醒" : null);
    }

    /** 新增/更新托管关键词规则（按租户+用户+关键词幂等） */
    public Map<String, Object> ruleSave(Map<String, Object> body) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        String keyword = trimToNull(str(body.get("keyword")));
        if (keyword == null) {
            throw new ServiceException("[IM_AI_RULE_KEYWORD_REQUIRED] 规则关键词不能为空");
        }
        if (keyword.length() > MAX_RULE_KEYWORD) {
            keyword = keyword.substring(0, MAX_RULE_KEYWORD);
        }
        String action = trimToNull(str(body.get("action")));
        action = action != null && RULE_ACTIONS.contains(action.toUpperCase()) ? action.toUpperCase() : "REMIND";
        int enabled = bool(body.get("enabled"), true) ? 1 : 0;
        ImAiTakeoverRule existing = ruleMapper.selectOne(new LambdaQueryWrapper<ImAiTakeoverRule>()
                .eq(ImAiTakeoverRule::getTenantId, tenantId)
                .eq(ImAiTakeoverRule::getUserId, actorId)
                .eq(ImAiTakeoverRule::getKeyword, keyword)
                .last("LIMIT 1"));
        LocalDateTime now = LocalDateTime.now();
        ImAiTakeoverRule row;
        if (existing != null) {
            ruleMapper.update(null, new LambdaUpdateWrapper<ImAiTakeoverRule>()
                    .eq(ImAiTakeoverRule::getId, existing.getId())
                    .set(ImAiTakeoverRule::getAction, action)
                    .set(ImAiTakeoverRule::getEnabled, enabled)
                    .set(ImAiTakeoverRule::getUpdatedAt, now));
            existing.setAction(action);
            existing.setEnabled(enabled);
            existing.setUpdatedAt(now);
            row = existing;
        } else {
            row = new ImAiTakeoverRule();
            row.setTenantId(tenantId);
            row.setUserId(actorId);
            row.setKeyword(keyword);
            row.setAction(action);
            row.setEnabled(enabled);
            row.setCreatedAt(now);
            row.setUpdatedAt(now);
            ruleMapper.insert(row);
        }
        guard.record(tenantId, actorId, "im.ai.rule.save", null, null, false,
                System.currentTimeMillis() - start, "keyword=" + keyword + ", enabled=" + enabled);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("rule", viewRule(row));
        return decorate(out, ruleWriteRefs(), true, null);
    }

    /** 删除托管关键词规则（仅本人） */
    public Map<String, Object> ruleDelete(Long id) {
        long start = System.currentTimeMillis();
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        if (id == null) {
            throw new ServiceException("[IM_AI_RULE_ID_REQUIRED] 规则ID不能为空");
        }
        int deleted = ruleMapper.delete(new LambdaQueryWrapper<ImAiTakeoverRule>()
                .eq(ImAiTakeoverRule::getId, id)
                .eq(ImAiTakeoverRule::getTenantId, tenantId)
                .eq(ImAiTakeoverRule::getUserId, actorId));
        guard.record(tenantId, actorId, "im.ai.rule.delete", null, null, false,
                System.currentTimeMillis() - start, "ruleId=" + id);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("deleted", deleted);
        return decorate(out, ruleWriteRefs(), deleted > 0, deleted > 0 ? null : "规则不存在或已删除");
    }

    // ============================ 审计查询 ============================

    /** 当前用户最近的 AI 操作审计 */
    public Map<String, Object> auditList(Integer limit) {
        String tenantId = support.requirePermission(PERM);
        Long actorId = support.actorId();
        List<ImAiAuditLog> rows = auditLogMapper.selectList(new LambdaQueryWrapper<ImAiAuditLog>()
                .eq(ImAiAuditLog::getTenantId, tenantId)
                .eq(ImAiAuditLog::getUserId, actorId)
                .orderByDesc(ImAiAuditLog::getId)
                .last("LIMIT " + clamp(limit, 50, 100)));
        List<Map<String, Object>> items = new ArrayList<>();
        for (ImAiAuditLog row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.getId());
            item.put("action", row.getAction());
            item.put("sessionId", row.getSessionId());
            item.put("sessionType", row.getSessionType());
            item.put("blocked", Boolean.TRUE.equals(row.getBlocked()));
            item.put("durationMs", row.getDurationMs());
            item.put("detail", row.getDetail());
            item.put("createdAt", row.getCreatedAt() == null ? null : DATETIME.format(row.getCreatedAt()));
            items.add(item);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("items", items);
        out.put("count", items.size());
        return decorate(out, auditRefs(), !items.isEmpty(),
                items.isEmpty() ? "暂无 AI 操作审计记录" : null);
    }

    // ============================ 内部实现 ============================

    /** 聚合内部实现：委派 im.unread.aggregate 并叠加托管规则 */
    @SuppressWarnings("unchecked")
    private Map<String, Object> aggregateInternal(String tenantId, Long actorId, int limit) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("limit", limit);
        Map<String, Object> delegated = support.delegate("im.unread.aggregate", tenantId, actorId, args);
        List<Map<String, Object>> sessions = new ArrayList<>();
        Object rawSessions = delegated == null ? null : delegated.get("sessions");
        if (rawSessions instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> m) {
                    sessions.add(new LinkedHashMap<>((Map<String, Object>) m));
                }
            }
        }
        Map<String, Object> totals = new LinkedHashMap<>();
        Object rawTotals = delegated == null ? null : delegated.get("totals");
        if (rawTotals instanceof Map<?, ?> tm) {
            totals.putAll((Map<String, Object>) tm);
        }
        applyTakeoverRules(tenantId, actorId, sessions, totals);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("sessions", sessions);
        out.put("totals", totals);
        out.put("generatedAt", DATETIME.format(LocalDateTime.now()));
        return out;
    }

    /** 把托管规则关键词命中情况写入会话行，并统计命中数 */
    private void applyTakeoverRules(String tenantId, Long actorId, List<Map<String, Object>> sessions,
                                    Map<String, Object> totals) {
        List<ImAiTakeoverRule> rules = ruleMapper.selectList(new LambdaQueryWrapper<ImAiTakeoverRule>()
                .eq(ImAiTakeoverRule::getTenantId, tenantId)
                .eq(ImAiTakeoverRule::getUserId, actorId)
                .eq(ImAiTakeoverRule::getEnabled, 1));
        if (rules.isEmpty() || sessions.isEmpty()) {
            totals.putIfAbsent("ruleMatched", 0);
            return;
        }
        List<String> keywords = new ArrayList<>();
        for (ImAiTakeoverRule rule : rules) {
            String kw = trimToNull(rule.getKeyword());
            if (kw != null) {
                keywords.add(kw);
            }
        }
        int matchedSessions = 0;
        for (Map<String, Object> row : sessions) {
            String text = str(row.get("lastMessage"));
            if (text == null || text.isBlank()) {
                continue;
            }
            String lower = text.toLowerCase();
            List<String> matched = new ArrayList<>();
            for (String kw : keywords) {
                if (lower.contains(kw.toLowerCase())) {
                    matched.add(kw);
                }
            }
            if (!matched.isEmpty()) {
                matchedSessions++;
                row.put("matchedRules", matched);
                row.put("ruleReminder", "命中托管规则关键词：" + String.join("、", matched));
            }
        }
        totals.put("ruleMatched", matchedSessions);
    }

    /** 摘要内部实现（不含审计，由调用方记录一次） */
    private Map<String, Object> digestInternal(String tenantId, Long actorId, boolean useModel,
                                               int limit, long start) {
        Map<String, Object> agg = aggregateInternal(tenantId, actorId, limit);
        List<Map<String, Object>> sessions = rows(agg.get("sessions"));
        Map<String, Object> totals = mapOf(agg.get("totals"));
        String ruleText = buildRuleDigest(sessions, totals);
        String digestText = ruleText;
        boolean modelUsed = false;
        boolean degraded = false;
        Map<String, Object> model = new LinkedHashMap<>();
        if (useModel && !sessions.isEmpty()) {
            try {
                guard.checkRate(actorId, "digest", 10);
            } catch (ServiceException ex) {
                // 摘要被限流时回落规则摘要，不直接报错打断用户查看
                degraded = true;
            }
            if (!degraded) {
                ImAiTextGenerator.Generated generated = textGenerator.generate(
                        DIGEST_SYSTEM_PROMPT, buildDigestFacts(sessions, totals),
                        correlationId(), 400, 0.2d, true);
                model = generated.model();
                if (generated.live()) {
                    digestText = generated.text();
                    modelUsed = true;
                } else {
                    degraded = true;
                }
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("digestText", digestText);
        out.put("modelUsed", modelUsed);
        out.put("degraded", degraded);
        out.put("model", model);
        out.put("totals", totals);
        out.put("sessions", sessions);
        out.put("generatedAt", DATETIME.format(LocalDateTime.now()));
        return out;
    }

    /** 规则摘要：无模型或模型失败时的确定性兜底 */
    private static String buildRuleDigest(List<Map<String, Object>> sessions, Map<String, Object> totals) {
        if (sessions.isEmpty()) {
            return "当前没有未读或待回复的会话。";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("未读/待回复会话 ").append(sessions.size()).append(" 个，未读 ")
                .append(totals.getOrDefault("totalUnread", 0)).append(" 条，@我 ")
                .append(totals.getOrDefault("totalMention", 0)).append(" 条，我未回复 ")
                .append(totals.getOrDefault("waitingReply", 0)).append(" 个。");
        int size = Math.min(sessions.size(), 6);
        for (int i = 0; i < size; i++) {
            Map<String, Object> row = sessions.get(i);
            sb.append("\n• ").append(nameOf(row)).append("：");
            List<String> flags = new ArrayList<>();
            if (intOf(row.get("unread")) > 0) {
                flags.add("未读" + row.get("unread"));
            }
            if (intOf(row.get("mentionUnread")) > 0) {
                flags.add("@我" + row.get("mentionUnread"));
            }
            if (Boolean.TRUE.equals(row.get("waitingReply"))) {
                flags.add("我未回复");
            }
            if (!flags.isEmpty()) {
                sb.append("[").append(String.join("/", flags)).append("] ");
            }
            String from = str(row.get("lastFromName"));
            if (from != null && !from.isBlank()) {
                sb.append(from).append("：");
            }
            sb.append(truncate(str(row.get("lastMessage")), 60));
            if (row.get("ruleReminder") != null) {
                sb.append("（").append(row.get("ruleReminder")).append("）");
            }
        }
        return sb.toString();
    }

    /** 提供给模型的事实文本：只含聚合结果字段，不附带其他会话 */
    private static String buildDigestFacts(List<Map<String, Object>> sessions, Map<String, Object> totals) {
        StringBuilder sb = new StringBuilder();
        sb.append("统计：未读会话 ").append(totals.getOrDefault("unreadSessions", 0))
                .append("，未读消息 ").append(totals.getOrDefault("totalUnread", 0))
                .append("，@我 ").append(totals.getOrDefault("totalMention", 0))
                .append("，我未回复会话 ").append(totals.getOrDefault("waitingReply", 0)).append("。\n");
        int size = Math.min(sessions.size(), 10);
        for (int i = 0; i < size; i++) {
            Map<String, Object> row = sessions.get(i);
            sb.append(i + 1).append(". 会话：").append(nameOf(row))
                    .append("（").append("group".equals(str(row.get("type"))) ? "群聊" : "单聊").append("）")
                    .append("；未读=").append(intOf(row.get("unread")))
                    .append("；@我=").append(intOf(row.get("mentionUnread")))
                    .append("；我未回复=").append(Boolean.TRUE.equals(row.get("waitingReply")))
                    .append("；最近消息：").append(truncate(str(row.get("lastMessage")), 150));
            if (row.get("ruleReminder") != null) {
                sb.append("；").append(row.get("ruleReminder"));
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private ImAiTodo requireOwnedTodo(String tenantId, Long actorId, Long id) {
        if (id == null) {
            throw new ServiceException("[IM_AI_TODO_ID_REQUIRED] 待办ID不能为空");
        }
        ImAiTodo row = todoMapper.selectOne(new LambdaQueryWrapper<ImAiTodo>()
                .eq(ImAiTodo::getId, id)
                .eq(ImAiTodo::getTenantId, tenantId)
                .eq(ImAiTodo::getUserId, actorId)
                .last("LIMIT 1"));
        if (row == null) {
            throw new ServiceException("[IM_AI_TODO_NOT_FOUND] 待办不存在或无权操作");
        }
        return row;
    }

    /** 标记订阅当天已执行（条件更新作为跨请求幂等闸门） */
    private void markDigestRan(String tenantId, Long actorId, LocalDate today) {
        digestSubMapper.update(null, new LambdaUpdateWrapper<ImAiDigestSub>()
                .eq(ImAiDigestSub::getUserId, actorId)
                .eq(ImAiDigestSub::getTenantId, tenantId)
                .set(ImAiDigestSub::getLastRunDate, today)
                .set(ImAiDigestSub::getUpdatedAt, LocalDateTime.now()));
    }

    private static Map<String, Object> viewTodo(ImAiTodo row) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", row.getId());
        item.put("sessionId", row.getSessionId());
        item.put("sessionType", row.getSessionType());
        item.put("sessionName", row.getSessionName());
        item.put("content", row.getContent());
        item.put("status", row.getStatus());
        item.put("calendarEventId", row.getCalendarEventId());
        item.put("scheduleStartTime", row.getScheduleStartTime() == null ? null
                : DATETIME.format(row.getScheduleStartTime()));
        item.put("scheduleEndTime", row.getScheduleEndTime() == null ? null
                : DATETIME.format(row.getScheduleEndTime()));
        item.put("createdAt", row.getCreatedAt() == null ? null : DATETIME.format(row.getCreatedAt()));
        return item;
    }

    private static Map<String, Object> viewRule(ImAiTakeoverRule row) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", row.getId());
        item.put("keyword", row.getKeyword());
        item.put("action", row.getAction());
        item.put("enabled", row.getEnabled() != null && row.getEnabled() == 1);
        return item;
    }

    private static Map<String, Object> viewDigest(ImAiDigest row) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", row.getId());
        item.put("digestDate", row.getDigestDate() == null ? null : row.getDigestDate().toString());
        item.put("content", row.getContent());
        item.put("createdAt", row.getCreatedAt() == null ? null : DATETIME.format(row.getCreatedAt()));
        return item;
    }

    /** 兼容委派层返回实体（CalendarEventVO）或 Map 两种形态，提取日程 ID */
    private static String extractEventId(Object event) {
        if (event == null) {
            return null;
        }
        if (event instanceof Map<?, ?> map) {
            for (String key : List.of("id", "eventId", "event_id")) {
                Object value = map.get(key);
                if (value != null && !String.valueOf(value).isBlank()) {
                    return String.valueOf(value);
                }
            }
            return null;
        }
        try {
            Object value = event.getClass().getMethod("getId").invoke(event);
            return value == null ? null : String.valueOf(value);
        } catch (Exception ex) {
            return null;
        }
    }

    /** 解析时间字符串：兼容 yyyy-MM-dd HH:mm[:ss] 与 ISO 本地时间 */
    private static LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return LocalDateTime.parse(trimmed, FLEX_DATETIME);
        } catch (DateTimeParseException ignored) {
            // 继续尝试 ISO
        }
        try {
            return LocalDateTime.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private static String correlationId() {
        String trace = MDC.get("traceId");
        return trace == null || trace.isBlank() ? UUID.randomUUID().toString() : trace;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> rows(Object value) {
        if (value instanceof List<?> list) {
            return (List<Map<String, Object>>) list;
        }
        return List.of();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mapOf(Object value) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return new LinkedHashMap<>();
    }

    /** 会话展示名兜底，避免摘要里出现 null */
    private static String nameOf(Map<String, Object> row) {
        String name = trimToNull(str(row.get("name")));
        return name == null ? "未命名会话" : name;
    }

    private static int intOf(Object value) {
        return value instanceof Number n ? n.intValue() : 0;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        String oneLine = value.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= max ? oneLine : oneLine.substring(0, max) + "…";
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static Integer num(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Long lng(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static boolean bool(Object value, boolean defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Number n) {
            return n.intValue() != 0;
        }
        String text = String.valueOf(value).trim().toLowerCase();
        if ("true".equals(text) || "1".equals(text)) {
            return true;
        }
        if ("false".equals(text) || "0".equals(text)) {
            return false;
        }
        return defaultValue;
    }

    /** 数值夹取：null 取默认值，低于 min 用 min，高于 max 用 max */
    private static int clamp(Integer value, int defaultValue, int max) {
        int v = value == null ? defaultValue : value;
        return Math.max(1, Math.min(v, max));
    }

    // ============================ 结果增强（sourceRefs / dataReady / notice） ============================

    private static Map<String, Object> objectRef(String id, String title, String metricKey) {
        Map<String, Object> ref = new LinkedHashMap<>();
        ref.put("type", "object");
        ref.put("id", id);
        ref.put("title", title);
        ref.put("route", "/wecom");
        if (metricKey != null) {
            ref.put("metricKey", metricKey);
        }
        return ref;
    }

    private static Map<String, Object> tableRef(String table) {
        Map<String, Object> ref = new LinkedHashMap<>();
        ref.put("type", "table");
        ref.put("id", table);
        ref.put("title", table);
        ref.put("route", "/wecom");
        return ref;
    }

    /** 统一补齐来源引用、数据就绪标记与提示；dataReady=false 时 notice 必须非空。 */
    private static Map<String, Object> decorate(Map<String, Object> out, List<Map<String, Object>> sourceRefs,
                                                boolean dataReady, String notice) {
        String finalNotice = notice;
        if (!dataReady && (finalNotice == null || finalNotice.isBlank())) {
            finalNotice = "暂无数据，可前往经典页面查看或稍后重试";
        }
        out.put("sourceRefs", sourceRefs);
        out.put("dataReady", dataReady);
        out.put("notice", finalNotice);
        return out;
    }

    private static List<Map<String, Object>> todoReadRefs() {
        return List.of(objectRef("ImAiTodo", "IM AI 待办", "im.ai.todo.count"), tableRef("im_ai_todo"));
    }

    private static List<Map<String, Object>> todoWriteRefs() {
        return List.of(objectRef("ImAiTodo", "IM AI 待办", null), tableRef("im_ai_todo"));
    }

    private static List<Map<String, Object>> unreadRefs() {
        return List.of(objectRef("D2ImMessage", "IM 会话与消息", null), tableRef("im_message"));
    }

    private static List<Map<String, Object>> digestRefs() {
        return List.of(objectRef("D2ImMessage", "IM 会话与消息", null),
                objectRef("ImAiDigest", "IM AI 未读摘要", "im.ai.digest.count"));
    }

    private static List<Map<String, Object>> digestSubRefs() {
        return List.of(objectRef("ImAiDigestSub", "IM AI 定时摘要订阅", null), tableRef("im_ai_digest_sub"));
    }

    private static List<Map<String, Object>> digestHistoryRefs() {
        return List.of(objectRef("ImAiDigest", "IM AI 未读摘要", "im.ai.digest.count"), tableRef("im_ai_digest"));
    }

    private static List<Map<String, Object>> digestCheckRefs() {
        return List.of(objectRef("ImAiDigest", "IM AI 未读摘要", "im.ai.digest.count"), tableRef("im_ai_digest"));
    }

    private static List<Map<String, Object>> ruleReadRefs() {
        return List.of(objectRef("ImAiTakeoverRule", "IM AI 托管规则", null), tableRef("im_ai_takeover_rule"));
    }

    private static List<Map<String, Object>> ruleWriteRefs() {
        return List.of(objectRef("ImAiTakeoverRule", "IM AI 托管规则", null), tableRef("im_ai_takeover_rule"));
    }

    private static List<Map<String, Object>> auditRefs() {
        return List.of(objectRef("ImAiAuditLog", "IM AI 审计日志", null), tableRef("im_ai_audit_log"));
    }
}

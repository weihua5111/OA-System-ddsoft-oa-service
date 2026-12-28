package org.flowengine.studio.application.ai.session;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.domain.ai.session.StudioAiSession;
import org.flowengine.studio.domain.ai.session.StudioAiSessionRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * STUDIO-AI-10 多轮编辑会话应用服务：
 * <ul>
 *   <li>会话获取/创建（同一租户内 sessionId 唯一；绑定页面；非管理员仅本人会话，越权明确拒绝）；</li>
 *   <li>成功轮次记录（历史最多保留 20 轮，追加到 history；更新选区/baseRevision/lastPatch/lastDraftId/turnCount）；</li>
 *   <li>失败记录只更新 lastErrorCode，不清空历史与 lastDraftId（冲突/失败保留草稿与会话上下文）；</li>
 *   <li>列表/详情/重置（reset 幂等清空上下文，保留会话身份与页面绑定）。</li>
 * </ul>
 * 租户隔离：显式租户经 {@link TenantIsolationGuard#requireTenantForRequest} 校验（当前无环境租户的
 * worker 线程允许显式 tenantId 继续），持久化层由全局租户插件统一补列与过滤。
 * 20261227-chenweihua STUDIO-AI-10
 */
@Service
@RequiredArgsConstructor
public class StudioAiSessionApplicationService {

    public static final int DEFAULT_LIST_LIMIT = 20;
    public static final int MAX_LIST_LIMIT = 50;
    public static final String STATUS_ACTIVE = "ACTIVE";
    private static final Pattern SESSION_ID_PATTERN = Pattern.compile("^[A-Za-z0-9_.:-]{1,64}$");
    private static final int MAX_INSTRUCTION_CHARS = 200;
    private static final int MAX_TITLE_CHARS = 80;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final StudioAiSessionRepository repository;

    /** 生成新的会话 ID（满足 {@link #isValidSessionId(String)}）。 */
    public static String newSessionId() {
        return "s-" + UUID.randomUUID().toString().replace("-", "");
    }

    public static boolean isValidSessionId(String sessionId) {
        return sessionId != null && SESSION_ID_PATTERN.matcher(sessionId.trim()).matches();
    }

    /**
     * 多轮编辑 turn 前获取或创建会话。已存在会话时必须属于当前用户（或管理员）且绑定页面一致，
     * 否则抛出明确业务异常（编排器映射为 SESSION_INVALID）。
     */
    public StudioAiSession getOrCreateForTurn(String tenantId, Long userId, boolean admin, String sessionId,
                                              Long pageId, Long projectId, String instruction,
                                              String selectionJson, List<String> selectedNodeIds) {
        requireIdentity(tenantId, userId, "StudioAiSessionApplicationService.getOrCreate");
        String normalized = sessionId == null ? "" : sessionId.trim();
        if (!isValidSessionId(normalized)) {
            throw new ServiceException("会话ID非法（仅允许字母/数字/下划线/点/冒号/短横线，最长 64）");
        }
        if (pageId == null) {
            throw new ServiceException("多轮编辑会话必须绑定页面");
        }
        StudioAiSession existing = repository.selectBySessionId(normalized);
        if (existing != null) {
            assertAccessible(existing, userId, admin);
            if (existing.getPageId() != null && !existing.getPageId().equals(pageId)) {
                throw new ServiceException("会话与目标页面不匹配，请新建会话");
            }
            return existing;
        }
        LocalDateTime now = LocalDateTime.now();
        StudioAiSession session = new StudioAiSession()
                .setSessionId(normalized)
                .setProjectId(projectId)
                .setPageId(pageId)
                .setUserId(String.valueOf(userId))
                .setTitle(clip(instruction, MAX_TITLE_CHARS))
                .setSelectedNodeIdsJson(writeJson(selectedNodeIds == null ? List.of() : selectedNodeIds))
                .setSelectionJson(normalizeJsonObject(selectionJson))
                .setBaseRevision(null)
                .setLastDraftId(null)
                .setLastPatchJson(null)
                .setHistoryJson("[]")
                .setTurnCount(0)
                .setStatus(STATUS_ACTIVE)
                .setLastErrorCode(null)
                .setCreatedBy(String.valueOf(userId))
                .setCreateTime(now)
                .setUpdateTime(now)
                .setDelFlag(0);
        try {
            repository.insert(session);
            return session;
        } catch (RuntimeException e) {
            // 并发创建同 sessionId：唯一索引拒绝后回读并做同样的归属/页面校验
            StudioAiSession concurrent = repository.selectBySessionId(normalized);
            if (concurrent == null) {
                throw e;
            }
            assertAccessible(concurrent, userId, admin);
            if (concurrent.getPageId() != null && !concurrent.getPageId().equals(pageId)) {
                throw new ServiceException("会话与目标页面不匹配，请新建会话");
            }
            return concurrent;
        }
    }

    /** 记录一次成功轮次：追加历史（最多最近 20 轮），更新选区/baseRevision/最近补丁/最近草稿。 */
    public StudioAiSession recordTurn(String tenantId, Long userId, boolean admin, StudioAiSession session,
                                      String instruction, Collection<String> ops, Collection<String> added,
                                      Collection<String> updated, Collection<String> removed, Long draftId,
                                      Integer baseRevision, String selectionJson,
                                      List<String> selectedNodeIds, String lastPatchJson) {
        requireIdentity(tenantId, userId, "StudioAiSessionApplicationService.recordTurn");
        if (session == null || session.getId() == null) {
            throw new ServiceException("会话不存在");
        }
        assertAccessible(session, userId, admin);
        List<Map<String, Object>> history = SessionContextAssembler.historyEntries(session.getHistoryJson());
        int nextTurn = (session.getTurnCount() == null ? 0 : session.getTurnCount()) + 1;
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("turn", nextTurn);
        entry.put("instruction", clip(instruction, MAX_INSTRUCTION_CHARS));
        entry.put("ops", safeList(ops));
        entry.put("added", safeList(added));
        entry.put("updated", safeList(updated));
        entry.put("removed", safeList(removed));
        entry.put("draftId", draftId);
        entry.put("baseRevision", baseRevision);
        history.add(entry);
        while (history.size() > SessionContextAssembler.MAX_HISTORY_TURNS) {
            history.remove(0);
        }
        LocalDateTime now = LocalDateTime.now();
        session.setHistoryJson(writeJson(history))
                .setTurnCount(nextTurn)
                .setLastPatchJson(lastPatchJson == null || lastPatchJson.isBlank() ? "{}" : lastPatchJson)
                .setLastDraftId(draftId)
                .setBaseRevision(baseRevision)
                .setSelectionJson(normalizeJsonObject(selectionJson))
                .setSelectedNodeIdsJson(writeJson(selectedNodeIds == null ? List.of() : selectedNodeIds))
                .setLastErrorCode(null)
                .setStatus(STATUS_ACTIVE)
                .setUpdateTime(now);
        repository.updateContext(session);
        return session;
    }

    /** 记录失败错误码（保留历史与 lastDraftId，不修改选区与最近补丁）。 */
    public void recordFailure(String tenantId, Long userId, boolean admin, StudioAiSession session,
                              String errorCode) {
        if (session == null || session.getId() == null) {
            return;
        }
        requireIdentity(tenantId, userId, "StudioAiSessionApplicationService.recordFailure");
        assertAccessible(session, userId, admin);
        session.setLastErrorCode(errorCode == null || errorCode.isBlank() ? null : errorCode.trim())
                .setUpdateTime(LocalDateTime.now());
        repository.updateContext(session);
    }

    /** 会话列表（非管理员仅返回本人会话；管理员返回租户内会话）。 */
    public List<StudioAiSession> listOwned(String tenantId, Long userId, boolean admin, Long projectId, Long pageId,
                                           String status, int limit) {
        requireIdentity(tenantId, userId, "StudioAiSessionApplicationService.listOwned");
        String normalizedStatus = status == null || status.isBlank() ? null : status.trim().toUpperCase(Locale.ROOT);
        int safeLimit = Math.max(1, Math.min(limit <= 0 ? DEFAULT_LIST_LIMIT : limit, MAX_LIST_LIMIT));
        String ownerFilter = admin ? null : String.valueOf(userId);
        return repository.selectListByCondition(projectId, pageId, ownerFilter, normalizedStatus, safeLimit);
    }

    /** 按 sessionId 查询会话详情（非管理员仅可访问本人会话）。 */
    public StudioAiSession getOwned(String tenantId, Long userId, boolean admin, String sessionId) {
        requireIdentity(tenantId, userId, "StudioAiSessionApplicationService.getOwned");
        if (sessionId == null || sessionId.isBlank()) {
            throw new ServiceException("sessionId 不能为空");
        }
        if (!isValidSessionId(sessionId)) {
            throw new ServiceException("会话ID格式不正确");
        }
        StudioAiSession session = repository.selectBySessionId(sessionId.trim());
        if (session == null) {
            throw new ServiceException("会话不存在");
        }
        assertAccessible(session, userId, admin);
        return session;
    }

    /** 重置会话上下文（幂等；清空选区/历史/最近补丁/错误码/最近草稿/baseRevision；保留会话身份与页面绑定）。 */
    public StudioAiSession resetOwned(String tenantId, Long userId, boolean admin, String sessionId) {
        StudioAiSession session = getOwned(tenantId, userId, admin, sessionId);
        session.setSelectedNodeIdsJson("[]")
                .setSelectionJson("{}")
                .setBaseRevision(null)
                .setLastDraftId(null)
                .setLastPatchJson(null)
                .setHistoryJson("[]")
                .setTurnCount(0)
                .setLastErrorCode(null)
                .setStatus(STATUS_ACTIVE)
                .setUpdateTime(LocalDateTime.now());
        repository.updateContext(session);
        return session;
    }

    /** 会话视图（REST 与 Action 扩展共用；JSONB 字段解析为对象/数组，解析失败降级空值不泄露原文）。 */
    public static Map<String, Object> toView(StudioAiSession session) {
        Map<String, Object> view = new LinkedHashMap<>();
        if (session == null) {
            return view;
        }
        view.put("id", session.getId() == null ? null : String.valueOf(session.getId()));
        view.put("sessionId", session.getSessionId());
        view.put("projectId", session.getProjectId() == null ? null : String.valueOf(session.getProjectId()));
        view.put("pageId", session.getPageId() == null ? null : String.valueOf(session.getPageId()));
        view.put("userId", session.getUserId());
        view.put("title", session.getTitle());
        view.put("selectedNodeIds", parseJson(session.getSelectedNodeIdsJson(), List.of()));
        view.put("selection", parseJson(session.getSelectionJson(), Map.of()));
        view.put("baseRevision", session.getBaseRevision());
        view.put("lastDraftId", session.getLastDraftId() == null ? null : String.valueOf(session.getLastDraftId()));
        view.put("lastPatch", parseJson(session.getLastPatchJson(), Map.of()));
        view.put("history", parseJson(session.getHistoryJson(), List.of()));
        view.put("turnCount", session.getTurnCount() == null ? 0 : session.getTurnCount());
        view.put("status", session.getStatus());
        view.put("lastErrorCode", session.getLastErrorCode());
        view.put("createdBy", session.getCreatedBy());
        view.put("createTime", session.getCreateTime());
        view.put("updateTime", session.getUpdateTime());
        return view;
    }

    /** 解析 JSON 字符串数组（用于读取会话已记录的选中节点 id）。 */
    public static List<String> parseStringList(String json) {
        List<String> out = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return out;
        }
        try {
            JsonNode root = MAPPER.readTree(json);
            if (root != null && root.isArray()) {
                for (JsonNode item : root) {
                    if (item != null && item.isTextual() && !item.asText().isBlank()) {
                        out.add(item.asText().trim());
                    }
                }
            }
        } catch (Exception ignored) {
            // 畸形 JSON 安全返回空列表
        }
        return out;
    }

    private static Object parseJson(String json, Object fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        try {
            Object parsed = MAPPER.readValue(json, Object.class);
            return parsed == null ? fallback : parsed;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static void assertAccessible(StudioAiSession session, Long userId, boolean admin) {
        if (admin) {
            return;
        }
        if (userId == null || session.getUserId() == null || !String.valueOf(userId).equals(session.getUserId())) {
            throw new ServiceException("无权访问该会话");
        }
    }

    private static void requireIdentity(String tenantId, Long userId, String action) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, action);
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
    }

    private static String normalizeJsonObject(String json) {
        if (json == null || json.isBlank()) {
            return "{}";
        }
        try {
            JsonNode node = MAPPER.readTree(json.trim());
            if (node != null && node.isObject()) {
                return MAPPER.writeValueAsString(node);
            }
            if (node != null && node.isArray()) {
                List<String> ids = new ArrayList<>();
                for (JsonNode item : node) {
                    if (item != null && item.isTextual() && !item.asText().isBlank()) {
                        ids.add(item.asText().trim());
                    }
                }
                Map<String, Object> wrapped = new LinkedHashMap<>();
                wrapped.put("nodeIds", ids);
                return MAPPER.writeValueAsString(wrapped);
            }
        } catch (Exception ignored) {
            // 非法选区 JSON 归一为空对象
        }
        return "{}";
    }

    private static List<String> safeList(Collection<String> values) {
        List<String> out = new ArrayList<>();
        if (values != null) {
            for (String value : values) {
                if (value != null && !value.isBlank()) {
                    out.add(value.trim());
                }
            }
        }
        return out;
    }

    private static String clip(String value, int maxChars) {
        if (value == null) {
            return null;
        }
        String compact = value.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").trim();
        if (compact.isEmpty()) {
            return null;
        }
        return compact.length() <= maxChars ? compact : compact.substring(0, maxChars);
    }

    private static String writeJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            return "[]";
        }
    }
}

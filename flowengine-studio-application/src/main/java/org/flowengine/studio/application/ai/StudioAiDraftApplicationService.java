package org.flowengine.studio.application.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.application.StudioAccessGuard;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.repository.StudioAiDraftRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Studio AI 生成治理链应用服务：草稿持久化 → 结构校验 → 差异预览 → 人工确认 →
 * 页面补丁 → 版本快照 → 可回退。
 * <p>
 * 不变量：模型结果绝不经本服务外直达页面；确认应用统一走显式身份的
 * {@link StudioPageApplicationService#patchOwned} 与 {@link StudioVersionApplicationService#createSnapshotOwned}。
 */
@Service
@RequiredArgsConstructor
public class StudioAiDraftApplicationService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_PROMPT_CHARS = 8000;
    private static final int MAX_LIST_LIMIT = 50;

    private final StudioAiDraftRepository studioAiDraftRepository;
    private final StudioPageApplicationService studioPageApplicationService;
    private final StudioVersionApplicationService studioVersionApplicationService;
    private final StudioAccessGuard studioAccessGuard;

    /**
     * 保存模型生成草稿。仅 UI_GENERATION 且指定 pageId 时调用。
     */
    @Transactional(rollbackFor = Exception.class)
    public StudioAiDraft createDraft(String tenantId, Long userId, boolean admin, Long pageId, String providerId,
                                     AiGenerationRequest request, AiGenerationResult result) {
        requireIdentity(tenantId, userId, "StudioAiDraftApplicationService.createDraft");
        if (pageId == null) {
            throw new ServiceException("生成草稿必须指定页面ID");
        }
        if (request == null || result == null
                || request.taskType() != AiTaskType.UI_GENERATION
                || result.taskType() != AiTaskType.UI_GENERATION) {
            throw new ServiceException("仅 UI 生成结果支持保存页面草稿");
        }
        String prompt = request.prompt() == null ? "" : request.prompt();
        if (prompt.length() > MAX_PROMPT_CHARS) {
            prompt = prompt.substring(0, MAX_PROMPT_CHARS);
        }
        StudioPage page = studioPageApplicationService.selectOwned(tenantId, userId, admin, pageId);
        studioAccessGuard.assertAccessibleOwned(page.getProjectId(), userId, admin);
        LocalDateTime now = LocalDateTime.now();
        StudioAiDraft draft = new StudioAiDraft()
                .setProjectId(page.getProjectId())
                .setPageId(pageId)
                .setTaskType(request.taskType().name())
                .setUiMode(resolveUiMode(result, request).name())
                .setProviderId(providerId)
                .setPrompt(prompt)
                .setBaseRevision(page.getRevision())
                .setStatus("DRAFT")
                .setResultJson(writeJson(result))
                .setPreviewJson(buildPreview(page, result))
                .setVersion(1)
                .setCreatedBy(String.valueOf(userId))
                .setCreateTime(now)
                .setUpdateTime(now);
        studioAiDraftRepository.insert(draft);
        return draft;
    }

    /** 查询草稿详情（显式身份 + 项目归属校验）。 */
    public StudioAiDraft getOwned(String tenantId, Long userId, boolean admin, Long draftId) {
        requireIdentity(tenantId, userId, "StudioAiDraftApplicationService.getOwned");
        return requireAccessibleDraft(userId, admin, draftId);
    }

    /** 查询某个页面最近的 AI 草稿列表。 */
    public List<StudioAiDraft> listOwned(String tenantId, Long userId, boolean admin, Long pageId, int limit) {
        requireIdentity(tenantId, userId, "StudioAiDraftApplicationService.listOwned");
        if (pageId == null) {
            throw new ServiceException("页面ID不能为空");
        }
        StudioPage page = studioPageApplicationService.selectOwned(tenantId, userId, admin, pageId);
        int safeLimit = Math.max(1, Math.min(limit, MAX_LIST_LIMIT));
        return studioAiDraftRepository.selectListByPage(page.getProjectId(), pageId, safeLimit);
    }

    /**
     * 人工确认并应用草稿：页面补丁 + 应用前后各一次版本快照，全部在同一事务内。
     * 应用前快照 ID 即回退目标，保证可一键回退。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> applyOwned(String tenantId, Long userId, boolean admin, Long draftId,
                                          Integer expectedRevision, String versionLabel) {
        requireIdentity(tenantId, userId, "StudioAiDraftApplicationService.applyOwned");
        StudioAiDraft draft = requireAccessibleDraft(userId, admin, draftId);
        if (!"DRAFT".equals(draft.getStatus())) {
            throw new ServiceException("草稿已处理，不能重复应用");
        }
        StudioPage current = studioPageApplicationService.selectOwned(tenantId, userId, admin, draft.getPageId());
        if (!draft.getProjectId().equals(current.getProjectId())) {
            throw new ServiceException("草稿与页面归属不一致");
        }
        if (expectedRevision != null && !expectedRevision.equals(current.getRevision())) {
            throw new ServiceException("页面已被其他会话修改，请刷新后重试");
        }
        if (!draft.getBaseRevision().equals(current.getRevision())) {
            throw new ServiceException("页面内容已变化，请重新生成预览后再应用");
        }
        PatchPayload patch = parsePatch(draft.getPreviewJson());
        String label = versionLabel == null || versionLabel.isBlank()
                ? "AI 应用：" + labelSuffix(draft.getPrompt()) : versionLabel.trim();
        Long rollbackVersionId = studioVersionApplicationService.createSnapshotOwned(
                tenantId, userId, admin, draft.getProjectId(), draft.getPageId(), "应用前快照 · " + label);
        int newRevision = studioPageApplicationService.patchOwned(tenantId, userId, admin, draft.getPageId(),
                current.getRevision(), patch.upserts(), patch.deletes(), null);
        Long appliedVersionId = studioVersionApplicationService.createSnapshotOwned(
                tenantId, userId, admin, draft.getProjectId(), draft.getPageId(), label);
        int rows = studioAiDraftRepository.markApplied(draft.getId(), draft.getVersion(), newRevision,
                rollbackVersionId, appliedVersionId);
        if (rows == 0) {
            throw new ServiceException("草稿已被其他会话处理，请刷新后重试");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("draftId", String.valueOf(draft.getId()));
        out.put("pageId", String.valueOf(draft.getPageId()));
        out.put("revision", newRevision);
        out.put("rollbackVersionId", String.valueOf(rollbackVersionId));
        out.put("appliedVersionId", String.valueOf(appliedVersionId));
        out.put("status", "APPLIED");
        return out;
    }

    /**
     * 回退已应用的 AI 草稿：恢复到应用前版本快照，并把草稿置为 REVERTED。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> rollbackOwned(String tenantId, Long userId, boolean admin, Long draftId) {
        requireIdentity(tenantId, userId, "StudioAiDraftApplicationService.rollbackOwned");
        StudioAiDraft draft = requireAccessibleDraft(userId, admin, draftId);
        if (!"APPLIED".equals(draft.getStatus())) {
            throw new ServiceException("仅已应用的草稿支持回退");
        }
        if (draft.getRollbackVersionId() == null) {
            throw new ServiceException("缺少应用前快照，无法回退");
        }
        int newRevision = studioVersionApplicationService.restoreOwned(tenantId, userId, admin,
                draft.getRollbackVersionId());
        int rows = studioAiDraftRepository.markReverted(draft.getId(), draft.getVersion(), newRevision);
        if (rows == 0) {
            throw new ServiceException("草稿已被其他会话处理，请刷新后重试");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("draftId", String.valueOf(draft.getId()));
        out.put("pageId", String.valueOf(draft.getPageId()));
        out.put("revision", newRevision);
        out.put("status", "REVERTED");
        return out;
    }

    private StudioAiDraft requireAccessibleDraft(Long userId, boolean admin, Long draftId) {
        if (draftId == null) {
            throw new ServiceException("草稿ID不能为空");
        }
        StudioAiDraft draft = studioAiDraftRepository.selectById(draftId);
        if (draft == null) {
            throw new ServiceException("AI 草稿不存在或已被删除");
        }
        studioAccessGuard.assertAccessibleOwned(draft.getProjectId(), userId, admin);
        return draft;
    }

    private String buildPreview(StudioPage page, AiGenerationResult result) {
        AiUiGenerationMode mode = result.uiMode() == null ? AiUiGenerationMode.PAGE : result.uiMode();
        Map<String, JsonNode> existing = readExistingNodes(page.getContent());
        ArrayNode generatedArray = MAPPER.createArrayNode();
        for (AiGeneratedNode node : result.nodes()) {
            generatedArray.add(toCanvasUpsert(node));
        }
        List<String> generatedIds = new ArrayList<>();
        ObjectNode preview = MAPPER.createObjectNode();
        preview.put("pageId", page.getId());
        preview.put("projectId", page.getProjectId());
        preview.put("baseRevision", page.getRevision() == null ? 0 : page.getRevision());
        preview.put("mode", mode == AiUiGenerationMode.PAGE ? "replace" : "merge");
        preview.set("upserts", generatedArray);
        ArrayNode deletes = MAPPER.createArrayNode();
        ArrayNode changes = MAPPER.createArrayNode();
        Set<String> keepIds = new LinkedHashSet<>();
        int added = 0;
        int updated = 0;
        for (JsonNode generated : generatedArray) {
            String id = generated.path("id").asText();
            if (id.isBlank()) {
                throw new ServiceException("生成结果包含空节点ID，无法生成差异预览");
            }
            generatedIds.add(id);
            keepIds.add(id);
            JsonNode old = existing.get(id);
            if (old == null) {
                added++;
                changes.add(change(id, "added", List.of()));
            } else {
                List<String> fields = changedFields(old, generated);
                if (!fields.isEmpty()) {
                    updated++;
                    changes.add(change(id, "updated", fields));
                }
            }
        }
        int removed = 0;
        if (mode == AiUiGenerationMode.PAGE) {
            for (String existingId : existing.keySet()) {
                if (!keepIds.contains(existingId)) {
                    deletes.add(existingId);
                    removed++;
                    changes.add(change(existingId, "removed", List.of()));
                }
            }
        }
        preview.set("deletes", deletes);
        preview.set("changes", changes);
        preview.put("added", added);
        preview.put("updated", updated);
        preview.put("removed", removed);
        preview.put("nodeCount", generatedIds.size());
        return writeJson(preview);
    }

    /**
     * 生成节点落成与前端画布一致的 ComponentSchema：
     * 后端协议枚举大写（RECT）必须归一为画布小写 type（rect），并补齐全部布局默认字段；
     * 否则补丁落库后画布渲染器无法识别类型而整页空白。
     */
    private static ObjectNode toCanvasUpsert(AiGeneratedNode node) {
        ObjectNode upsert = MAPPER.createObjectNode();
        upsert.put("id", node.id());
        upsert.put("type", node.type().name().toLowerCase(Locale.ROOT));
        upsert.put("left", node.left());
        upsert.put("top", node.top());
        upsert.put("width", node.width());
        upsert.put("height", node.height());
        upsert.put("rotate", node.rotate());
        upsert.put("name", node.name());
        upsert.put("zIndex", 0);
        upsert.put("locked", false);
        upsert.put("hidden", false);
        upsert.putNull("groupId");
        if (node.parentId() == null || node.parentId().isBlank()) {
            upsert.putNull("parentId");
        } else {
            upsert.put("parentId", node.parentId());
        }
        upsert.set("style", MAPPER.valueToTree(node.style() == null ? Map.of() : node.style()));
        Map<String, Object> props = node.props() == null ? Map.of() : node.props();
        upsert.put("radius", props.get("radius") instanceof Number n ? n.doubleValue() : 0);
        upsert.put("opacity", props.get("opacity") instanceof Number n ? n.doubleValue() : 1);
        upsert.set("props", MAPPER.valueToTree(props));
        return upsert;
    }

    private static ObjectNode change(String nodeId, String kind, List<String> fields) {
        ObjectNode item = MAPPER.createObjectNode();
        item.put("nodeId", nodeId);
        item.put("kind", kind);
        ArrayNode arr = MAPPER.createArrayNode();
        fields.forEach(arr::add);
        item.set("fields", arr);
        return item;
    }

    private static List<String> changedFields(JsonNode oldNode, JsonNode newNode) {
        List<String> fields = new ArrayList<>();
        Iterator<Map.Entry<String, JsonNode>> it = newNode.properties().iterator();
        while (it.hasNext()) {
            Map.Entry<String, JsonNode> entry = it.next();
            JsonNode oldValue = oldNode.get(entry.getKey());
            if (oldValue == null || !oldValue.equals(entry.getValue())) {
                fields.add(entry.getKey());
            }
        }
        return fields;
    }

    private static Map<String, JsonNode> readExistingNodes(String content) {
        Map<String, JsonNode> nodes = new LinkedHashMap<>();
        if (content == null || content.isBlank()) {
            return nodes;
        }
        try {
            JsonNode root = MAPPER.readTree(content);
            JsonNode array = root.has("nodes") ? root.get("nodes") : root.get("components");
            if (array != null && array.isArray()) {
                for (JsonNode node : array) {
                    String id = node.path("id").asText();
                    if (!id.isBlank()) {
                        nodes.put(id, node);
                    }
                }
            }
            return nodes;
        } catch (Exception e) {
            throw new ServiceException("页面内容无法解析，不能生成 AI 差异预览");
        }
    }

    private static PatchPayload parsePatch(String previewJson) {
        try {
            JsonNode preview = MAPPER.readTree(previewJson == null || previewJson.isBlank() ? "{}" : previewJson);
            JsonNode upsertsNode = preview.get("upserts");
            List<Map<String, Object>> upserts = new ArrayList<>();
            if (upsertsNode != null && upsertsNode.isArray()) {
                for (JsonNode node : upsertsNode) {
                    Map<String, Object> map = new HashMap<>();
                    Iterator<Map.Entry<String, JsonNode>> fields = node.properties().iterator();
                    while (fields.hasNext()) {
                        Map.Entry<String, JsonNode> entry = fields.next();
                        map.put(entry.getKey(), MAPPER.convertValue(entry.getValue(), Object.class));
                    }
                    upserts.add(map);
                }
            }
            List<String> deletes = new ArrayList<>();
            JsonNode deletesNode = preview.get("deletes");
            if (deletesNode != null && deletesNode.isArray()) {
                for (JsonNode id : deletesNode) {
                    deletes.add(id.asText());
                }
            }
            return new PatchPayload(upserts, deletes);
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("AI 草稿预览数据损坏，请重新生成");
        }
    }

    private static AiUiGenerationMode resolveUiMode(AiGenerationResult result, AiGenerationRequest request) {
        if (result.uiMode() != null) {
            return result.uiMode();
        }
        return request.uiMode() == null ? AiUiGenerationMode.PAGE : request.uiMode();
    }

    private static String labelSuffix(String prompt) {
        if (prompt == null || prompt.isBlank()) {
            return "AI 生成";
        }
        String single = prompt.replaceAll("\\s+", " ").trim();
        return single.length() <= 40 ? single : single.substring(0, 40) + "…";
    }

    private static String writeJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new ServiceException("AI 草稿序列化失败");
        }
    }

    private static void requireIdentity(String tenantId, Long userId, String action) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, action);
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
    }

    private record PatchPayload(List<Map<String, Object>> upserts, List<String> deletes) {
    }
}
package org.flowengine.studio.application.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.application.StudioAccessGuard;
import org.flowengine.studio.application.StudioEventApplicationService;
import org.flowengine.studio.application.StudioPageApplicationService;
import org.flowengine.studio.application.StudioProjectApplicationService;
import org.flowengine.studio.application.StudioVariableApplicationService;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.application.ai.catalog.StudioCatalogLoader;
import org.flowengine.studio.application.ai.catalog.StudioCatalogValidator;
import org.flowengine.studio.application.ai.generation.GeneratedPageData;
import org.flowengine.studio.application.ai.generation.GeneratedRuntimeDataMapper;
import org.flowengine.studio.application.ai.patch.PatchDraftPayload;
import org.flowengine.studio.application.ai.patch.RevisionConflictException;
import org.flowengine.studio.application.ai.validation.StudioAiValidationLimits;
import org.flowengine.studio.application.dto.StudioEventBatchRequest;
import org.flowengine.studio.application.dto.StudioVariableBatchRequest;
import org.flowengine.studio.domain.ai.AiGeneratedNode;
import org.flowengine.studio.domain.ai.AiGenerationRequest;
import org.flowengine.studio.domain.ai.AiGenerationResult;
import org.flowengine.studio.domain.ai.AiTaskType;
import org.flowengine.studio.domain.ai.AiUiGenerationMode;
import org.flowengine.studio.domain.ai.generation.DraftNavigationEvent;
import org.flowengine.studio.domain.ai.generation.DraftPagePlan;
import org.flowengine.studio.domain.ai.generation.DraftTargetType;
import org.flowengine.studio.domain.model.entity.StudioAiDraft;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.repository.StudioAiDraftRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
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
    /** 20261227-chenweihua STUDIO-AI-09：单次批量模块生成允许的最大页面数与每页节点数。 */
    private static final int MAX_TARGET_PAGES = 20;
    private static final int MAX_PAGE_NODES = 80;
    private static final int MAX_TARGET_EVENTS = 100;
    private static final int DEFAULT_PAGE_WIDTH = 1440;
    private static final int DEFAULT_PAGE_HEIGHT = 900;

    private final StudioAiDraftRepository studioAiDraftRepository;
    private final StudioPageApplicationService studioPageApplicationService;
    private final StudioVersionApplicationService studioVersionApplicationService;
    private final StudioAccessGuard studioAccessGuard;

    /**
     * 20261227-chenweihua STUDIO-AI-09：新建目标草稿应用所需的项目/事件领域服务。
     * 用可选字段注入以保持既有构造签名（既有单测/调用方不受影响）；应用 NEW_* 草稿时缺失则显式报错。
     */
    @Autowired(required = false)
    private StudioProjectApplicationService studioProjectApplicationService;
    @Autowired(required = false)
    private StudioEventApplicationService studioEventApplicationService;
    /**
     * 20261227-chenweihua STUDIO-AI-12-R1：apply 阶段把生成变量写入运行期表 studio_variable 所需领域服务。
     * 同样用可选字段注入保持既有构造签名；仅当草稿携带变量时缺失才显式报错。
     */
    @Autowired(required = false)
    private StudioVariableApplicationService studioVariableApplicationService;

    /** 仅供同包单测装配新建目标/运行期持久化所需依赖（生产环境由 Spring 字段注入）。 */
    void bindTargetDependencies(StudioProjectApplicationService projectApplicationService,
                                StudioEventApplicationService eventApplicationService,
                                StudioVariableApplicationService variableApplicationService) {
        this.studioProjectApplicationService = projectApplicationService;
        this.studioEventApplicationService = eventApplicationService;
        this.studioVariableApplicationService = variableApplicationService;
    }

    /**
     * 保存模型生成草稿。仅 UI_GENERATION 且指定 pageId 时调用。
     */
    @Transactional(rollbackFor = Exception.class)
    public StudioAiDraft createDraft(String tenantId, Long userId, boolean admin, Long pageId, String providerId,
                                     AiGenerationRequest request, AiGenerationResult result) {
        return createDraftInternal(tenantId, userId, admin, pageId, providerId, request, result,
                GeneratedPageData.EMPTY);
    }

    /**
     * 20261227-chenweihua STUDIO-AI-12：保存携带数据/事件扩展（dataSources/variables/events/节点扩展）的页面草稿。
     * 与 {@link #createDraft} 同规则；仅当存在扩展数据时由编排器经本重载落草稿（既有调用链不变）。
     */
    @Transactional(rollbackFor = Exception.class)
    public StudioAiDraft createDraftWithProtocol(String tenantId, Long userId, boolean admin, Long pageId,
                                                 String providerId, AiGenerationRequest request,
                                                 AiGenerationResult result, GeneratedPageData pageData) {
        return createDraftInternal(tenantId, userId, admin, pageId, providerId, request, result,
                pageData == null ? GeneratedPageData.EMPTY : pageData);
    }

    /**
     * 20261227-chenweihua STUDIO-AI-10：保存多轮元素级 Patch 草稿（PAGE_PATCH，preview.mode=patch）。
     * <p>
     * 与整页生成草稿的差异：
     * <ul>
     *   <li>upserts 只包含发生变更/新增的完整画布节点（由 {@code StudioPatchEngine} 按元素 id 产出），
     *       deletes 为被删除节点 id，绝不整页覆盖；</li>
     *   <li>创建前按 expectedBaseRevision 再次核验页面 revision，冲突抛
     *       {@link RevisionConflictException}（不建草稿，既有草稿与页面保持不变）；</li>
     *   <li>preview 携带 patches（已应用 op 列表）与 patch 变更统计，既有 applyOwned 直接消费
     *       upserts/deletes 完成按 id 合并。</li>
     * </ul>
     */
    @Transactional(rollbackFor = Exception.class)
    public StudioAiDraft createPatchDraft(String tenantId, Long userId, boolean admin, Long pageId,
                                          Integer expectedBaseRevision, String providerId, String prompt,
                                          PatchDraftPayload payload) {
        requireIdentity(tenantId, userId, "StudioAiDraftApplicationService.createPatchDraft");
        if (pageId == null) {
            throw new ServiceException("生成草稿必须指定页面ID");
        }
        if (payload == null) {
            throw new ServiceException("补丁草稿载荷不能为空");
        }
        StudioPage page = studioPageApplicationService.selectOwned(tenantId, userId, admin, pageId);
        studioAccessGuard.assertAccessibleOwned(page.getProjectId(), userId, admin);
        int currentRevision = page.getRevision() == null ? 0 : page.getRevision();
        if (expectedBaseRevision != null && expectedBaseRevision != currentRevision) {
            throw new RevisionConflictException("页面已被其他会话修改（当前 revision=" + currentRevision
                    + "，请求 baseRevision=" + expectedBaseRevision + "），请刷新后重试");
        }
        List<Map<String, Object>> upserts = normalizePatchUpserts(payload.upserts());
        List<String> deletes = new ArrayList<>();
        Set<String> deleteSeen = new LinkedHashSet<>();
        for (String id : payload.deletes()) {
            if (id == null || id.isBlank()) {
                throw new ServiceException("补丁删除节点 id 不能为空");
            }
            if (deleteSeen.add(id.trim())) {
                deletes.add(id.trim());
            }
        }
        String normalizedPrompt = prompt == null ? "" : prompt;
        if (normalizedPrompt.length() > MAX_PROMPT_CHARS) {
            normalizedPrompt = normalizedPrompt.substring(0, MAX_PROMPT_CHARS);
        }
        ObjectNode preview = MAPPER.createObjectNode();
        preview.put("pageId", page.getId());
        preview.put("projectId", page.getProjectId());
        preview.put("baseRevision", currentRevision);
        preview.put("mode", "patch");
        preview.set("upserts", MAPPER.valueToTree(upserts));
        preview.set("deletes", MAPPER.valueToTree(deletes));
        preview.set("changes", MAPPER.valueToTree(payload.changes()));
        preview.set("patches", MAPPER.valueToTree(payload.appliedOps()));
        preview.put("added", Math.max(0, payload.added()));
        preview.put("updated", Math.max(0, payload.updated()));
        preview.put("removed", Math.max(0, payload.removed()));
        preview.put("nodeCount", Math.max(0, payload.nodeCount()));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("taskType", AiTaskType.UI_GENERATION.name());
        result.put("uiMode", AiUiGenerationMode.PAGE.name());
        result.put("mode", "patch");
        result.put("baseRevision", currentRevision);
        result.put("added", Math.max(0, payload.added()));
        result.put("updated", Math.max(0, payload.updated()));
        result.put("removed", Math.max(0, payload.removed()));
        result.put("nodeCount", Math.max(0, payload.nodeCount()));
        result.put("nodes", List.of());
        LocalDateTime now = LocalDateTime.now();
        StudioAiDraft draft = new StudioAiDraft()
                .setProjectId(page.getProjectId())
                .setPageId(pageId)
                .setTargetType(DraftTargetType.PAGE_PATCH.name())
                .setTaskType(AiTaskType.UI_GENERATION.name())
                .setUiMode(AiUiGenerationMode.PAGE.name())
                .setProviderId(providerId)
                .setPrompt(normalizedPrompt)
                .setBaseRevision(currentRevision)
                .setStatus("DRAFT")
                .setResultJson(writeJson(result))
                .setPreviewJson(writeJson(preview))
                .setVersion(1)
                .setCreatedBy(String.valueOf(userId))
                .setCreateTime(now)
                .setUpdateTime(now);
        studioAiDraftRepository.insert(draft);
        return draft;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> normalizePatchUpserts(List<Map<String, Object>> rawUpserts) {
        List<Map<String, Object>> upserts = new ArrayList<>();
        if (rawUpserts == null) {
            return upserts;
        }
        if (rawUpserts.size() > StudioAiValidationLimits.DEFAULT_MAX_NODES) {
            throw new ServiceException("补丁节点数超过上限 " + StudioAiValidationLimits.DEFAULT_MAX_NODES);
        }
        Set<String> ids = new LinkedHashSet<>();
        for (Map<String, Object> raw : rawUpserts) {
            if (raw == null) {
                continue;
            }
            Object idRaw = raw.get("id");
            String id = idRaw == null ? "" : String.valueOf(idRaw).trim();
            if (id.isEmpty()) {
                throw new ServiceException("补丁节点缺少节点ID");
            }
            if (!ids.add(id)) {
                throw new ServiceException("补丁节点ID重复: " + id);
            }
            Map<String, Object> node = new LinkedHashMap<>(raw);
            node.put("id", id);
            if (node.get("style") instanceof Map<?, ?> style) {
                node.put("style", normalizeStyle((Map<String, Object>) style));
            }
            upserts.add(node);
        }
        return upserts;
    }

    private StudioAiDraft createDraftInternal(String tenantId, Long userId, boolean admin, Long pageId,
                                              String providerId, AiGenerationRequest request,
                                              AiGenerationResult result, GeneratedPageData pageData) {
        requireIdentity(tenantId, userId, "StudioAiDraftApplicationService.createDraft");
        if (pageId == null) {
            throw new ServiceException("生成草稿必须指定页面ID");
        }
        if (request == null || result == null
                || request.taskType() != AiTaskType.UI_GENERATION
                || result.taskType() != AiTaskType.UI_GENERATION) {
            throw new ServiceException("仅 UI 生成结果支持保存页面草稿");
        }
        // 落库/预览前再按 Catalog 校验一遍：未知类型、不可生成类型、props 类型不匹配一律拒绝，
        // 未登记 props 键丢弃，确保非法节点绝不进入草稿。
        AiGenerationResult normalizedResult = normalizeGeneratedNodes(result);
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
                .setTargetType(DraftTargetType.PAGE_PATCH.name())
                .setTaskType(request.taskType().name())
                .setUiMode(resolveUiMode(result, request).name())
                .setProviderId(providerId)
                .setPrompt(prompt)
                .setBaseRevision(page.getRevision())
                .setStatus("DRAFT")
                .setResultJson(writeJson(normalizedResult))
                .setPreviewJson(buildPreview(page, normalizedResult, pageData))
                .setVersion(1)
                .setCreatedBy(String.valueOf(userId))
                .setCreateTime(now)
                .setUpdateTime(now);
        studioAiDraftRepository.insert(draft);
        return draft;
    }

    /**
     * 20261227-chenweihua STUDIO-AI-09 WP1：保存“新建页面 / 新建项目”目标草稿（含批量模块多页与页面跳转事件）。
     * <p>
     * 仅落草稿，不创建项目/页面；人工确认后由 {@link #applyOwned} 在同一事务内创建。
     * {@code pages} 每页节点逐一按 Catalog 归一；事件引用的页面 key 必须存在，避免应用时半途失败。
     */
    @Transactional(rollbackFor = Exception.class)
    public StudioAiDraft createTargetDraft(String tenantId, Long userId, boolean admin, String targetTypeRaw,
                                           Long projectId, String projectName, String projectType, String description,
                                           String providerId, String prompt, List<DraftPagePlan> pages,
                                           List<DraftNavigationEvent> events, String templateId, String blockId) {
        return createTargetDraftInternal(tenantId, userId, admin, targetTypeRaw, projectId, projectName,
                projectType, description, providerId, prompt, pages, events, templateId, blockId, Map.of());
    }

    /**
     * 20261227-chenweihua STUDIO-AI-12：保存携带每页数据/事件扩展的新建目标草稿（预览含 dataSources/variables/events）。
     */
    @Transactional(rollbackFor = Exception.class)
    public StudioAiDraft createTargetDraftWithProtocol(String tenantId, Long userId, boolean admin,
                                                       String targetTypeRaw, Long projectId, String projectName,
                                                       String projectType, String description,
                                                       String providerId, String prompt, List<DraftPagePlan> pages,
                                                       List<DraftNavigationEvent> events, String templateId,
                                                       String blockId,
                                                       Map<String, GeneratedPageData> pageDataByKey) {
        return createTargetDraftInternal(tenantId, userId, admin, targetTypeRaw, projectId, projectName,
                projectType, description, providerId, prompt, pages, events, templateId, blockId,
                pageDataByKey == null ? Map.of() : pageDataByKey);
    }

    private StudioAiDraft createTargetDraftInternal(String tenantId, Long userId, boolean admin,
                                                    String targetTypeRaw, Long projectId, String projectName,
                                                    String projectType, String description, String providerId,
                                                    String prompt, List<DraftPagePlan> pages,
                                                    List<DraftNavigationEvent> events, String templateId,
                                                    String blockId,
                                                    Map<String, GeneratedPageData> pageDataByKey) {
        requireIdentity(tenantId, userId, "StudioAiDraftApplicationService.createTargetDraft");
        DraftTargetType target;
        try {
            target = DraftTargetType.parse(targetTypeRaw);
        } catch (IllegalArgumentException e) {
            throw new ServiceException("不支持的草稿目标类型: " + targetTypeRaw);
        }
        if (target == null || target == DraftTargetType.PAGE_PATCH) {
            throw new ServiceException("新建目标草稿仅支持 NEW_PAGE / NEW_PROJECT");
        }
        if (target == DraftTargetType.NEW_PAGE) {
            if (projectId == null) {
                throw new ServiceException("新建页面草稿必须指定所属项目ID");
            }
            studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        } else {
            if (projectId != null) {
                throw new ServiceException("新建项目草稿不应指定项目ID");
            }
            if (projectName == null || projectName.isBlank()) {
                throw new ServiceException("新建项目草稿必须指定项目名称");
            }
            if (projectName.trim().length() > 200) {
                throw new ServiceException("项目名称不能超过 200 个字符");
            }
        }
        String normalizedPrompt = prompt == null ? "" : prompt;
        if (normalizedPrompt.length() > MAX_PROMPT_CHARS) {
            normalizedPrompt = normalizedPrompt.substring(0, MAX_PROMPT_CHARS);
        }
        List<DraftPagePlan> safePages = pages == null ? List.of() : pages;
        if (safePages.isEmpty()) {
            throw new ServiceException("生成结果至少包含 1 个页面");
        }
        if (safePages.size() > MAX_TARGET_PAGES) {
            throw new ServiceException("单次批量生成页面数不能超过 " + MAX_TARGET_PAGES);
        }
        Set<String> pageKeys = new LinkedHashSet<>();
        List<TargetPage> normalizedPages = new ArrayList<>(safePages.size());
        int totalNodes = 0;
        for (int i = 0; i < safePages.size(); i++) {
            DraftPagePlan plan = safePages.get(i);
            if (plan == null) {
                throw new ServiceException("第 " + (i + 1) + " 个页面为空");
            }
            String key = plan.key() == null || plan.key().isBlank() ? "page_" + (i + 1) : plan.key().trim();
            if (key.length() > 64) {
                throw new ServiceException("页面 key 过长");
            }
            if (!pageKeys.add(key)) {
                throw new ServiceException("页面 key 重复: " + key);
            }
            if (plan.nodes() == null || plan.nodes().isEmpty()) {
                throw new ServiceException("页面「" + key + "」不包含任何节点");
            }
            if (plan.nodes().size() > MAX_PAGE_NODES) {
                throw new ServiceException("页面「" + key + "」节点数超过上限 " + MAX_PAGE_NODES);
            }
            String pageName = plan.name() == null || plan.name().isBlank()
                    ? "页面 " + (i + 1) : plan.name().trim();
            if (pageName.length() > 200) {
                throw new ServiceException("页面名称不能超过 200 个字符");
            }
            String role = plan.role() == null || plan.role().isBlank() ? "page" : plan.role().trim();
            List<AiGeneratedNode> normalizedNodes = normalizeGeneratedNodes(
                    new AiGenerationResult(AiTaskType.UI_GENERATION, AiUiGenerationMode.PAGE, plan.nodes(), List.of()))
                    .nodes();
            GeneratedPageData pageData = pageDataByKey.getOrDefault(key, GeneratedPageData.EMPTY);
            if (pageData == null) {
                pageData = GeneratedPageData.EMPTY;
            }
            List<Map<String, Object>> canvasNodes = new ArrayList<>(normalizedNodes.size());
            for (AiGeneratedNode node : normalizedNodes) {
                canvasNodes.add(toCanvasMap(toCanvasUpsert(node, pageData)));
            }
            totalNodes += normalizedNodes.size();
            normalizedPages.add(new TargetPage(key, pageName, role, DEFAULT_PAGE_WIDTH, DEFAULT_PAGE_HEIGHT,
                    canvasNodes, pageData));
        }
        List<DraftNavigationEvent> safeEvents = events == null ? List.of() : events;
        if (safeEvents.size() > MAX_TARGET_EVENTS) {
            throw new ServiceException("页面跳转事件不能超过 " + MAX_TARGET_EVENTS + " 条");
        }
        List<DraftNavigationEvent> normalizedEvents = new ArrayList<>(safeEvents.size());
        for (DraftNavigationEvent event : safeEvents) {
            if (event == null) {
                continue;
            }
            if (event.from() == null || event.from().isBlank() || !pageKeys.contains(event.from().trim())) {
                throw new ServiceException("页面跳转事件来源页面不存在: " + event.from());
            }
            if (event.to() == null || event.to().isBlank() || !pageKeys.contains(event.to().trim())) {
                throw new ServiceException("页面跳转事件目标页面不存在: " + event.to());
            }
            normalizedEvents.add(new DraftNavigationEvent(event.from().trim(), event.nodeId(), event.trigger(),
                    event.to().trim()));
        }
        String normalizedProjectName = target == DraftTargetType.NEW_PROJECT ? projectName.trim() : null;
        String normalizedProjectType = target == DraftTargetType.NEW_PROJECT
                ? (projectType == null || projectType.isBlank() ? "design" : projectType.trim()) : null;
        String normalizedDescription = target == DraftTargetType.NEW_PROJECT && description != null
                ? description.trim() : null;
        LocalDateTime now = LocalDateTime.now();
        StudioAiDraft draft = new StudioAiDraft()
                .setProjectId(target == DraftTargetType.NEW_PAGE ? projectId : null)
                .setPageId(null)
                .setTargetType(target.name())
                .setTaskType(AiTaskType.UI_GENERATION.name())
                .setUiMode(AiUiGenerationMode.PAGE.name())
                .setProviderId(providerId)
                .setPrompt(normalizedPrompt)
                .setBaseRevision(0)
                .setStatus("DRAFT")
                .setResultJson(writeJson(buildTargetResult(target, normalizedProjectName, normalizedPages,
                        normalizedEvents, templateId, blockId)))
                .setPreviewJson(writeJson(buildTargetPreview(target, projectId, normalizedProjectName,
                        normalizedProjectType, normalizedDescription, normalizedPages, normalizedEvents,
                        templateId, blockId, totalNodes)))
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
        DraftTargetType targetType = DraftTargetType.fromStored(draft.getTargetType());
        if (targetType == DraftTargetType.NEW_PAGE || targetType == DraftTargetType.NEW_PROJECT) {
            return applyNewTarget(tenantId, userId, admin, draft, targetType, versionLabel);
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
        // 20261227-chenweihua STUDIO-AI-12-R1：先把生成的数据源/事件/变量映射好并做装配校验（任何写入前失败不留副作用）。
        List<StudioEventBatchRequest.StudioEventUpsertItem> eventUpserts =
                GeneratedRuntimeDataMapper.toEventUpserts(patch.events(), patch.upserts());
        List<StudioVariableBatchRequest.StudioVariableUpsertItem> variableUpserts =
                GeneratedRuntimeDataMapper.toVariableUpserts(patch.variables(),
                        String.valueOf(draft.getProjectId()), String.valueOf(draft.getPageId()));
        if (!eventUpserts.isEmpty() && studioEventApplicationService == null) {
            throw new ServiceException("AI 事件持久化所需事件服务未装配");
        }
        if (!variableUpserts.isEmpty() && studioVariableApplicationService == null) {
            throw new ServiceException("AI 变量持久化所需变量服务未装配");
        }
        String label = versionLabel == null || versionLabel.isBlank()
                ? "AI 应用：" + labelSuffix(draft.getPrompt()) : versionLabel.trim();
        Long rollbackVersionId = studioVersionApplicationService.createSnapshotOwned(
                tenantId, userId, admin, draft.getProjectId(), draft.getPageId(), "应用前快照 · " + label);
        int newRevision = studioPageApplicationService.patchOwned(tenantId, userId, admin, draft.getPageId(),
                current.getRevision(), patch.upserts(), patch.deletes(), null);
        boolean hasDataSources = !patch.dataSources().isEmpty();
        if (hasDataSources) {
            // patchOwned 只合并节点（页面 content 顶层 dataSources 由 NodePatchApplier 原样保留，但无法写入新增定义），
            // 生成的数据源经既有 updateOwned 按 id 合并进页面文档顶层 dataSources（保留既有项、同 id 以生成项覆盖）；
            // 与 patch 同一事务。仅存在生成数据源时追加这一次写，旧路径保持单次 patchOwned 与 revision+1。
            StudioPage patched = studioPageApplicationService.selectOwned(tenantId, userId, admin, draft.getPageId());
            if (patched == null) {
                throw new ServiceException("页面不存在或已被删除");
            }
            String mergedContent = mergeDataSourcesIntoContent(patched.getContent(), patch.dataSources());
            newRevision = studioPageApplicationService.updateOwned(tenantId, userId, admin, draft.getPageId(),
                    patched.getRevision(), null, null, null, null, mergedContent);
        }
        // 页面级/节点级事件与变量写入运行期表（studio_event / studio_variable），与页面补丁同一事务。
        saveRuntimeData(tenantId, userId, admin, String.valueOf(draft.getProjectId()),
                String.valueOf(draft.getPageId()), eventUpserts, variableUpserts);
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
        out.put("appliedDataSources", hasDataSources ? patch.dataSources().size() : 0);
        out.put("appliedEvents", eventUpserts.size());
        out.put("appliedVariables", variableUpserts.size());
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
        if (draft.getProjectId() != null) {
            studioAccessGuard.assertAccessibleOwned(draft.getProjectId(), userId, admin);
        } else if (!admin && (userId == null || !String.valueOf(userId).equals(draft.getCreatedBy()))) {
            // 20261227-chenweihua STUDIO-AI-09：NEW_PROJECT 草稿应用前尚未绑定项目，仅创建人本人（或管理员）可访问
            throw new ServiceException("无权访问该 AI 草稿");
        }
        return draft;
    }

    /**
     * 20261227-chenweihua STUDIO-AI-09 WP1：应用“新建页面 / 新建项目”目标草稿。
     * 同一事务内：创建项目（NEW_PROJECT）与全部页面 → 写页面文档（含 dataSources）→
     * 每页事件/变量落运行期表（studio_event / studio_variable）→ 每页创建版本快照 →
     * 落页面跳转事件（经 StudioEventApplicationService.batchSaveOwned）→ CAS 回填草稿归属。
     * 任一步失败整体回滚，不产生半成品项目/页面。
     */
    private Map<String, Object> applyNewTarget(String tenantId, Long userId, boolean admin, StudioAiDraft draft,
                                               DraftTargetType targetType, String versionLabel) {
        if (studioProjectApplicationService == null || studioEventApplicationService == null) {
            throw new ServiceException("新建目标草稿应用所需的项目/事件服务未装配");
        }
        TargetPreview preview = parseTargetPreview(draft.getPreviewJson());
        if (preview.pages().isEmpty()) {
            throw new ServiceException("草稿缺少页面数据，请重新生成");
        }
        if (studioVariableApplicationService == null && hasPersistableVariables(preview.pages())) {
            throw new ServiceException("新建目标草稿应用所需的变量服务未装配");
        }
        String defaultLabel = (targetType == DraftTargetType.NEW_PROJECT ? "AI 新建项目：" : "AI 新建页面：")
                + labelSuffix(draft.getPrompt());
        String label = versionLabel == null || versionLabel.isBlank() ? defaultLabel : versionLabel.trim();
        Long projectId;
        List<Map<String, Object>> pageResults = new ArrayList<>();
        Map<String, Long> keyToPageId = new LinkedHashMap<>();
        if (targetType == DraftTargetType.NEW_PROJECT) {
            if (preview.projectName() == null || preview.projectName().isBlank()) {
                throw new ServiceException("草稿缺少项目名称，请重新生成");
            }
            StudioProject project = studioProjectApplicationService.createOwned(tenantId, userId,
                    preview.projectName(), preview.projectType(), preview.description());
            if (project == null || project.getId() == null) {
                throw new ServiceException("新建项目失败");
            }
            projectId = project.getId();
            applyPreviewPages(tenantId, userId, admin, projectId, preview.pages(), label,
                    pageResults, keyToPageId, true);
        } else {
            if (draft.getProjectId() == null) {
                throw new ServiceException("新建页面草稿缺少所属项目");
            }
            studioAccessGuard.assertAccessibleOwned(draft.getProjectId(), userId, admin);
            projectId = draft.getProjectId();
            applyPreviewPages(tenantId, userId, admin, projectId, preview.pages(), label,
                    pageResults, keyToPageId, false);
        }
        saveNavigationEvents(tenantId, userId, admin, projectId, keyToPageId, preview.events());
        Map<String, Object> first = pageResults.get(0);
        Long firstPageId = (Long) first.get("pageId");
        int firstRevision = (Integer) first.get("revision");
        Long firstVersionId = (Long) first.get("appliedVersionId");
        int rows = studioAiDraftRepository.markAppliedTarget(draft.getId(), draft.getVersion(),
                projectId, firstPageId, firstRevision, firstVersionId);
        if (rows == 0) {
            throw new ServiceException("草稿已被其他会话处理，请刷新后重试");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("draftId", String.valueOf(draft.getId()));
        out.put("targetType", targetType.name());
        out.put("projectId", String.valueOf(projectId));
        out.put("pageId", String.valueOf(firstPageId));
        out.put("revision", firstRevision);
        out.put("appliedVersionId", String.valueOf(firstVersionId));
        out.put("status", "APPLIED");
        List<Map<String, Object>> pagesOut = new ArrayList<>(pageResults.size());
        int appliedDataSources = 0;
        int appliedEvents = 0;
        int appliedVariables = 0;
        for (Map<String, Object> item : pageResults) {
            Map<String, Object> pageView = new LinkedHashMap<>();
            pageView.put("key", item.get("key"));
            pageView.put("name", item.get("name"));
            pageView.put("pageId", String.valueOf(item.get("pageId")));
            pageView.put("revision", item.get("revision"));
            pageView.put("appliedVersionId", String.valueOf(item.get("appliedVersionId")));
            pagesOut.add(pageView);
            appliedDataSources += intValue(item.get("appliedDataSources"));
            appliedEvents += intValue(item.get("appliedEvents"));
            appliedVariables += intValue(item.get("appliedVariables"));
        }
        out.put("pages", pagesOut);
        out.put("appliedDataSources", appliedDataSources);
        out.put("appliedEvents", appliedEvents);
        out.put("appliedVariables", appliedVariables);
        return out;
    }

    /**
     * 逐页落库：NEW_PROJECT 的首个页面复用项目服务已创建的默认页面（改名/改尺寸/写入文档），
     * 其余页面与 NEW_PAGE 全部通过 {@code StudioPageApplicationService.createOwned} 新建。
     */
    private void applyPreviewPages(String tenantId, Long userId, boolean admin, Long projectId,
                                   List<TargetPage> pages, String label, List<Map<String, Object>> pageResults,
                                   Map<String, Long> keyToPageId, boolean reuseDefaultPage) {
        StudioPage defaultPage = null;
        if (reuseDefaultPage) {
            List<StudioPage> existing = studioPageApplicationService.selectListByProject(projectId);
            if (existing != null && !existing.isEmpty()) {
                defaultPage = existing.stream()
                        .filter(p -> p.getDeletedAt() == null && !"1".equals(p.getDelFlag()))
                        .min(Comparator.comparing(p -> p.getSortOrder() == null ? Integer.MAX_VALUE : p.getSortOrder()))
                        .orElse(existing.get(0));
            }
        }
        for (int i = 0; i < pages.size(); i++) {
            TargetPage page = pages.get(i);
            // 20261227-chenweihua STUDIO-AI-12：页面数据源定义随页面文档落库（供后端 DataSource 代理取数）；
            // 运行期 events/variables 由独立表权威存储（建页拿到 pageId 后经 saveRuntimeData 写入），
            // content 落库前由 sanitizer 剥离 events/variables。
            Map<String, Object> contentMap = new LinkedHashMap<>();
            contentMap.put("nodes", page.nodes());
            if (page.data() != null && page.data().dataSources() != null && !page.data().dataSources().isEmpty()) {
                contentMap.put("dataSources", page.data().dataSources());
            }
            String content = writeJson(contentMap);
            Long pageId;
            int revision;
            if (i == 0 && defaultPage != null) {
                pageId = defaultPage.getId();
                int currentRevision = defaultPage.getRevision() == null ? 0 : defaultPage.getRevision();
                revision = studioPageApplicationService.updateOwned(tenantId, userId, admin, pageId,
                        currentRevision, page.name(), page.width(), page.height(), null, content);
            } else {
                StudioPage created = studioPageApplicationService.createOwned(tenantId, userId, projectId,
                        page.name(), page.width(), page.height(), null, null, content, null);
                if (created == null || created.getId() == null) {
                    throw new ServiceException("新建页面失败: " + page.name());
                }
                pageId = created.getId();
                revision = created.getRevision() == null ? 0 : created.getRevision();
            }
            // 20261227-chenweihua STUDIO-AI-12-R1：建页拿到 pageId 后，把该页生成的事件（页面级+节点级）
            // 与变量写入运行期表 studio_event / studio_variable（与建页、快照同一事务；空则 no-op）。
            List<StudioEventBatchRequest.StudioEventUpsertItem> eventUpserts =
                    GeneratedRuntimeDataMapper.toEventUpserts(page.data().events(), page.nodes());
            List<StudioVariableBatchRequest.StudioVariableUpsertItem> variableUpserts =
                    GeneratedRuntimeDataMapper.toVariableUpserts(page.data().variables(),
                            String.valueOf(projectId), String.valueOf(pageId));
            saveRuntimeData(tenantId, userId, admin, String.valueOf(projectId), String.valueOf(pageId),
                    eventUpserts, variableUpserts);
            Long versionId = studioVersionApplicationService.createSnapshotOwned(tenantId, userId, admin,
                    projectId, pageId, label + " · " + page.name());
            keyToPageId.put(page.key(), pageId);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("key", page.key());
            result.put("name", page.name());
            result.put("pageId", pageId);
            result.put("revision", revision);
            result.put("appliedVersionId", versionId);
            result.put("appliedDataSources", page.data().dataSources() == null ? 0 : page.data().dataSources().size());
            result.put("appliedEvents", eventUpserts.size());
            result.put("appliedVariables", variableUpserts.size());
            pageResults.add(result);
        }
    }

    /**
     * 20261227-chenweihua STUDIO-AI-12-R1：把已映射好的事件/变量批量写入运行期表
     * （经既有 StudioEventApplicationService / StudioVariableApplicationService 的显式身份入口）；
     * 空列表不调用（no-op）。
     */
    private void saveRuntimeData(String tenantId, Long userId, boolean admin, String projectId, String pageId,
                                 List<StudioEventBatchRequest.StudioEventUpsertItem> eventUpserts,
                                 List<StudioVariableBatchRequest.StudioVariableUpsertItem> variableUpserts) {
        if (eventUpserts != null && !eventUpserts.isEmpty()) {
            StudioEventBatchRequest request = new StudioEventBatchRequest();
            request.setProjectId(projectId);
            request.setPageId(pageId);
            request.setUpserts(eventUpserts);
            studioEventApplicationService.batchSaveOwned(tenantId, userId, admin, request);
        }
        if (variableUpserts != null && !variableUpserts.isEmpty()) {
            StudioVariableBatchRequest request = new StudioVariableBatchRequest();
            request.setProjectId(projectId);
            request.setPageId(pageId);
            request.setUpserts(variableUpserts);
            studioVariableApplicationService.batchSaveOwned(tenantId, userId, admin, request);
        }
    }

    /** 页面数据是否含可落运行期表的变量（scope 由映射器归一为 global/page，非空即需变量服务）。 */
    private static boolean hasPersistableVariables(List<TargetPage> pages) {
        if (pages == null) {
            return false;
        }
        for (TargetPage page : pages) {
            if (page != null && page.data() != null
                    && page.data().variables() != null && !page.data().variables().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /**
     * 把生成的数据源定义按 id 合并进页面 content 顶层 dataSources：既有项保留（不同 id 不覆盖），
     * 同 id 以生成项覆盖；其余顶层字段（nodes/comments/view 等）原样保留。
     */
    private static String mergeDataSourcesIntoContent(String content, List<Map<String, Object>> generated) {
        ObjectNode root;
        try {
            JsonNode parsed = MAPPER.readTree(content == null || content.isBlank() ? "{}" : content);
            if (!(parsed instanceof ObjectNode object)) {
                throw new ServiceException("页面内容无法解析，不能写入数据源定义");
            }
            root = object;
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("页面内容无法解析，不能写入数据源定义");
        }
        Map<String, Map<String, Object>> generatedById = new LinkedHashMap<>();
        List<Map<String, Object>> withoutId = new ArrayList<>();
        for (Map<String, Object> ds : generated) {
            if (ds == null) {
                continue;
            }
            String id = ds.get("id") == null ? "" : String.valueOf(ds.get("id")).trim();
            if (id.isEmpty()) {
                withoutId.add(ds);
            } else {
                generatedById.put(id, ds);
            }
        }
        ArrayNode merged = MAPPER.createArrayNode();
        Set<String> emitted = new LinkedHashSet<>();
        JsonNode existing = root.get("dataSources");
        if (existing != null && existing.isArray()) {
            for (JsonNode item : existing) {
                String id = item != null && item.isObject() ? item.path("id").asText("") : "";
                if (!id.isBlank() && generatedById.containsKey(id)) {
                    if (emitted.add(id)) {
                        merged.add(MAPPER.valueToTree(generatedById.get(id)));
                    }
                    continue;
                }
                merged.add(item == null ? MAPPER.nullNode() : item);
            }
        }
        for (Map.Entry<String, Map<String, Object>> entry : generatedById.entrySet()) {
            if (emitted.add(entry.getKey())) {
                merged.add(MAPPER.valueToTree(entry.getValue()));
            }
        }
        for (Map<String, Object> ds : withoutId) {
            merged.add(MAPPER.valueToTree(ds));
        }
        root.set("dataSources", merged);
        return writeJson(root);
    }

    private static int intValue(Object value) {
        return value instanceof Number n ? n.intValue() : 0;
    }

    /** 页面跳转事件经事件领域服务批量落库；目标页面 ID 用本次创建结果解析，支持跨页跳转。 */
    private void saveNavigationEvents(String tenantId, Long userId, boolean admin, Long projectId,
                                      Map<String, Long> keyToPageId, List<DraftNavigationEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        Map<Long, List<StudioEventBatchRequest.StudioEventUpsertItem>> grouped = new LinkedHashMap<>();
        Map<Long, Integer> sortCounters = new HashMap<>();
        int index = 0;
        for (DraftNavigationEvent event : events) {
            Long sourcePageId = keyToPageId.get(event.from());
            Long targetPageId = keyToPageId.get(event.to());
            if (sourcePageId == null || targetPageId == null) {
                throw new ServiceException("页面跳转事件引用的页面不存在: " + event.from() + " -> " + event.to());
            }
            Map<String, Object> action = new LinkedHashMap<>();
            action.put("id", "nav_" + index++);
            action.put("type", "navigate");
            action.put("targetId", String.valueOf(targetPageId));
            String actionsJson = writeJson(List.of(action));
            String nodeId = event.nodeId() == null ? "" : event.nodeId().trim();
            boolean component = !nodeId.isEmpty();
            StudioEventBatchRequest.StudioEventUpsertItem item =
                    new StudioEventBatchRequest.StudioEventUpsertItem();
            item.setNodeId(nodeId);
            item.setScope(component ? "component" : "page");
            item.setTrigger(event.trigger());
            item.setActions(actionsJson);
            int sortNo = sortCounters.merge(sourcePageId, 1, Integer::sum) - 1;
            item.setSortNo(sortNo);
            item.setEnabled("1");
            grouped.computeIfAbsent(sourcePageId, k -> new ArrayList<>()).add(item);
        }
        for (Map.Entry<Long, List<StudioEventBatchRequest.StudioEventUpsertItem>> entry : grouped.entrySet()) {
            StudioEventBatchRequest request = new StudioEventBatchRequest();
            request.setProjectId(String.valueOf(projectId));
            request.setPageId(String.valueOf(entry.getKey()));
            request.setUpserts(entry.getValue());
            studioEventApplicationService.batchSaveOwned(tenantId, userId, admin, request);
        }
    }

    private static ObjectNode buildTargetPreview(DraftTargetType target, Long projectId, String projectName,
                                                 String projectType, String description, List<TargetPage> pages,
                                                 List<DraftNavigationEvent> events, String templateId,
                                                 String blockId, int totalNodes) {
        ObjectNode preview = MAPPER.createObjectNode();
        preview.put("targetType", target.name());
        if (projectId != null) {
            preview.put("projectId", projectId);
        }
        if (projectName != null) {
            preview.put("projectName", projectName);
        }
        if (projectType != null) {
            preview.put("projectType", projectType);
        }
        if (description != null && !description.isBlank()) {
            preview.put("description", description);
        }
        preview.put("baseRevision", 0);
        preview.put("mode", "new");
        ObjectNode startPoint = MAPPER.createObjectNode();
        if (templateId != null && !templateId.isBlank()) {
            startPoint.put("templateId", templateId.trim());
        }
        if (blockId != null && !blockId.isBlank()) {
            startPoint.put("blockId", blockId.trim());
        }
        preview.set("startPoint", startPoint);
        ArrayNode pagesNode = MAPPER.createArrayNode();
        ArrayNode changes = MAPPER.createArrayNode();
        for (TargetPage page : pages) {
            ObjectNode pageNode = MAPPER.createObjectNode();
            pageNode.put("key", page.key());
            pageNode.put("name", page.name());
            pageNode.put("role", page.role());
            pageNode.put("width", page.width());
            pageNode.put("height", page.height());
            pageNode.put("nodeCount", page.nodes().size());
            pageNode.set("nodes", MAPPER.valueToTree(page.nodes()));
            if (page.data() != null && !page.data().isEmpty()) {
                if (page.data().dataSources() != null && !page.data().dataSources().isEmpty()) {
                    pageNode.set("dataSources", MAPPER.valueToTree(page.data().dataSources()));
                }
                if (page.data().variables() != null && !page.data().variables().isEmpty()) {
                    pageNode.set("variables", MAPPER.valueToTree(page.data().variables()));
                }
                if (page.data().events() != null && !page.data().events().isEmpty()) {
                    pageNode.set("events", MAPPER.valueToTree(page.data().events()));
                }
            }
            pagesNode.add(pageNode);
            for (Map<String, Object> node : page.nodes()) {
                String nodeId = String.valueOf(node.get("id"));
                changes.add(change(page.key() + ":" + nodeId, "added", List.of()));
            }
        }
        preview.set("pages", pagesNode);
        ArrayNode eventsNode = MAPPER.createArrayNode();
        for (DraftNavigationEvent event : events) {
            ObjectNode eventNode = MAPPER.createObjectNode();
            eventNode.put("from", event.from());
            eventNode.put("nodeId", event.nodeId());
            eventNode.put("trigger", event.trigger());
            eventNode.put("to", event.to());
            eventsNode.add(eventNode);
        }
        preview.set("events", eventsNode);
        preview.set("upserts", MAPPER.createArrayNode());
        preview.set("deletes", MAPPER.createArrayNode());
        preview.set("changes", changes);
        preview.put("added", totalNodes);
        preview.put("updated", 0);
        preview.put("removed", 0);
        preview.put("nodeCount", totalNodes);
        return preview;
    }

    private Map<String, Object> buildTargetResult(DraftTargetType target, String projectName,
                                                  List<TargetPage> pages, List<DraftNavigationEvent> events,
                                                  String templateId, String blockId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("taskType", AiTaskType.UI_GENERATION.name());
        result.put("targetType", target.name());
        if (projectName != null) {
            result.put("projectName", projectName);
        }
        List<Map<String, Object>> pageSummaries = new ArrayList<>(pages.size());
        for (TargetPage page : pages) {
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("key", page.key());
            summary.put("name", page.name());
            summary.put("role", page.role());
            summary.put("nodeCount", page.nodes().size());
            pageSummaries.add(summary);
        }
        result.put("pages", pageSummaries);
        result.put("events", events);
        Map<String, Object> startPoint = new LinkedHashMap<>();
        if (templateId != null && !templateId.isBlank()) {
            startPoint.put("templateId", templateId.trim());
        }
        if (blockId != null && !blockId.isBlank()) {
            startPoint.put("blockId", blockId.trim());
        }
        result.put("startPoint", startPoint);
        return result;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> toCanvasMap(ObjectNode node) {
        return MAPPER.convertValue(node, LinkedHashMap.class);
    }

    @SuppressWarnings("unchecked")
    private static TargetPreview parseTargetPreview(String previewJson) {
        try {
            JsonNode preview = MAPPER.readTree(previewJson == null || previewJson.isBlank() ? "{}" : previewJson);
            String projectName = preview.hasNonNull("projectName") ? preview.get("projectName").asText() : null;
            String projectType = preview.hasNonNull("projectType") ? preview.get("projectType").asText() : null;
            String description = preview.hasNonNull("description") ? preview.get("description").asText() : null;
            List<TargetPage> pages = new ArrayList<>();
            JsonNode pagesNode = preview.get("pages");
            if (pagesNode != null && pagesNode.isArray()) {
                for (JsonNode pageNode : pagesNode) {
                    String key = pageNode.path("key").asText("");
                    String name = pageNode.path("name").asText("");
                    String role = pageNode.path("role").asText("page");
                    int width = pageNode.path("width").asInt(DEFAULT_PAGE_WIDTH);
                    int height = pageNode.path("height").asInt(DEFAULT_PAGE_HEIGHT);
                    List<Map<String, Object>> nodes = new ArrayList<>();
                    JsonNode nodesNode = pageNode.get("nodes");
                    if (nodesNode != null && nodesNode.isArray()) {
                        for (JsonNode node : nodesNode) {
                            nodes.add(MAPPER.convertValue(node, LinkedHashMap.class));
                        }
                    }
                    if (key.isBlank() || nodes.isEmpty()) {
                        throw new ServiceException("草稿页面数据损坏，请重新生成");
                    }
                    GeneratedPageData pageData = new GeneratedPageData(
                            parseMapList(pageNode.get("dataSources")),
                            parseMapList(pageNode.get("variables")),
                            parseMapList(pageNode.get("events")),
                            Map.of());
                    pages.add(new TargetPage(key, name.isBlank() ? key : name, role,
                            width <= 0 ? DEFAULT_PAGE_WIDTH : width,
                            height <= 0 ? DEFAULT_PAGE_HEIGHT : height, nodes, pageData));
                }
            }
            List<DraftNavigationEvent> events = new ArrayList<>();
            JsonNode eventsNode = preview.get("events");
            if (eventsNode != null && eventsNode.isArray()) {
                for (JsonNode eventNode : eventsNode) {
                    events.add(new DraftNavigationEvent(
                            eventNode.path("from").asText(""),
                            eventNode.path("nodeId").asText(""),
                            eventNode.path("trigger").asText("click"),
                            eventNode.path("to").asText("")));
                }
            }
            return new TargetPreview(projectName, projectType == null || projectType.isBlank() ? "design" : projectType,
                    description, pages, events);
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("AI 草稿预览数据损坏，请重新生成");
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> parseMapList(JsonNode array) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (array == null || !array.isArray()) {
            return out;
        }
        for (JsonNode item : array) {
            if (item != null && item.isObject()) {
                out.add(MAPPER.convertValue(item, LinkedHashMap.class));
            }
        }
        return out;
    }

    private String buildPreview(StudioPage page, AiGenerationResult result, GeneratedPageData pageData) {
        AiUiGenerationMode mode = result.uiMode() == null ? AiUiGenerationMode.PAGE : result.uiMode();
        Map<String, JsonNode> existing = readExistingNodes(page.getContent());
        ArrayNode generatedArray = MAPPER.createArrayNode();
        for (AiGeneratedNode node : result.nodes()) {
            generatedArray.add(toCanvasUpsert(node, pageData));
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
        if (pageData != null && !pageData.isEmpty()) {
            if (pageData.dataSources() != null && !pageData.dataSources().isEmpty()) {
                preview.set("dataSources", MAPPER.valueToTree(pageData.dataSources()));
            }
            if (pageData.variables() != null && !pageData.variables().isEmpty()) {
                preview.set("variables", MAPPER.valueToTree(pageData.variables()));
            }
            if (pageData.events() != null && !pageData.events().isEmpty()) {
                preview.set("events", MAPPER.valueToTree(pageData.events()));
            }
        }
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
        return toCanvasUpsert(node, GeneratedPageData.EMPTY);
    }

    private static ObjectNode toCanvasUpsert(AiGeneratedNode node, GeneratedPageData pageData) {
        ObjectNode upsert = MAPPER.createObjectNode();
        upsert.put("id", node.id());
        // node.type() 已由 Catalog 校验器归一为快照规范 ComponentType（如 rect / richText / biz-xxx）
        upsert.put("type", node.type());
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
        upsert.set("style", MAPPER.valueToTree(normalizeStyle(node.style())));
        Map<String, Object> props = node.props() == null ? Map.of() : node.props();
        upsert.put("radius", props.get("radius") instanceof Number n ? n.doubleValue() : 0);
        upsert.put("opacity", props.get("opacity") instanceof Number n ? n.doubleValue() : 1);
        upsert.set("props", MAPPER.valueToTree(props));
        if (pageData != null && pageData.nodeExtras() != null) {
            GeneratedPageData.NodeExtras extras = pageData.nodeExtras().get(node.id());
            if (extras != null) {
                GeneratedPageData.applyNodeExtras(upsert, extras);
            }
        }
        return upsert;
    }

    /**
     * 20261227-chenweihua 把模型输出的 style 归一为画布 ComponentStyle 契约（白名单键 + Paint 结构）。
     * 模型常把 fill 写成裸颜色字符串（"#bbf7d0"），画布渲染只认 {type:'solid',color,opacity}，
     * 不归一会落库成透明节点：DOM 存在但肉眼空白。白名单外的键一律丢弃，避免模型夹带非契约字段。
     */
    public static Map<String, Object> normalizeStyle(Map<String, Object> raw) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            String key = entry.getKey() == null ? "" : entry.getKey();
            Object value = entry.getValue();
            if (value == null) {
                continue;
            }
            switch (key) {
                case "fill" -> {
                    Map<String, Object> paint = normalizePaint(value);
                    if (paint != null) {
                        out.put("fill", paint);
                    }
                }
                case "stroke" -> {
                    Map<String, Object> stroke = normalizeStroke(value);
                    if (stroke != null) {
                        out.put("stroke", stroke);
                    }
                }
                case "textPaint" -> {
                    // 文字渐变只接受 linear/radial；模型给裸色字符串时降级写进 color
                    if (value instanceof String colorText && !colorText.isBlank()) {
                        out.putIfAbsent("color", colorText.trim());
                    } else if (value instanceof Map<?, ?> map && isGradientType(map.get("type"))) {
                        Map<String, Object> paint = normalizePaint(value);
                        if (paint != null) {
                            out.put("textPaint", paint);
                        }
                    }
                }
                case "color", "fontFamily", "fontStyle", "textAlign", "vAlign",
                        "textDecoration", "textCase", "textOverflow", "blendMode" -> {
                    if (value instanceof String text && !text.isBlank()) {
                        out.put(key, text.trim());
                    }
                }
                case "fontSize", "fontWeight", "lineHeight", "letterSpacing", "paragraphSpacing", "backdropBlur" -> {
                    if (value instanceof Number number && Double.isFinite(number.doubleValue())) {
                        out.put(key, number);
                    }
                }
                case "clip" -> {
                    if (value instanceof Boolean flag) {
                        out.put("clip", flag);
                    }
                }
                case "shadow", "innerShadow" -> {
                    List<Map<String, Object>> shadows = normalizeShadows(value);
                    if (!shadows.isEmpty()) {
                        out.put(key, shadows);
                    }
                }
                default -> {
                    // 契约外样式键忽略，画布 ComponentStyle 白名单外内容不允许进入页面文档
                }
            }
        }
        return out;
    }

    private static Map<String, Object> normalizePaint(Object value) {
        if (value instanceof String text) {
            String color = text.trim();
            if (color.isEmpty() || "transparent".equalsIgnoreCase(color)) {
                return null;
            }
            if ("none".equalsIgnoreCase(color)) {
                return Map.of("type", "none");
            }
            return solidPaint(color, 1d);
        }
        if (!(value instanceof Map<?, ?> map)) {
            return null;
        }
        Object rawType = map.get("type");
        String type = rawType instanceof String s ? s.trim().toLowerCase(Locale.ROOT) : "";
        if (type.isEmpty()) {
            // 模型有时省略 type 只给 color：按纯色兜底
            if (map.get("color") instanceof String color && !color.isBlank()) {
                return solidPaint(color.trim(), readOpacity(map.get("opacity")));
            }
            return null;
        }
        switch (type) {
            case "none":
                return Map.of("type", "none");
            case "solid": {
                if (!(map.get("color") instanceof String color) || color.isBlank()) {
                    return null;
                }
                return solidPaint(color.trim(), readOpacity(map.get("opacity")));
            }
            case "linear": {
                List<Map<String, Object>> stops = normalizeStops(map.get("stops"));
                if (stops.isEmpty()) {
                    return null;
                }
                Map<String, Object> paint = new LinkedHashMap<>();
                paint.put("type", "linear");
                paint.put("angle", map.get("angle") instanceof Number n && Double.isFinite(n.doubleValue())
                        ? n.doubleValue() : 0d);
                paint.put("stops", stops);
                return paint;
            }
            case "radial": {
                List<Map<String, Object>> stops = normalizeStops(map.get("stops"));
                if (stops.isEmpty()) {
                    return null;
                }
                Map<String, Object> paint = new LinkedHashMap<>();
                paint.put("type", "radial");
                paint.put("stops", stops);
                if (map.get("center") instanceof Map<?, ?> center
                        && center.get("x") instanceof Number x && center.get("y") instanceof Number y) {
                    Map<String, Object> point = new LinkedHashMap<>();
                    point.put("x", clamp01(x.doubleValue()));
                    point.put("y", clamp01(y.doubleValue()));
                    paint.put("center", point);
                }
                return paint;
            }
            case "image": {
                if (!(map.get("url") instanceof String url) || !isSafeImageUrl(url.trim())) {
                    return null;
                }
                Map<String, Object> paint = new LinkedHashMap<>();
                paint.put("type", "image");
                paint.put("url", url.trim());
                String fit = map.get("fit") instanceof String f ? f.trim().toLowerCase(Locale.ROOT) : "cover";
                paint.put("fit", Set.of("fill", "contain", "cover", "tile", "none").contains(fit) ? fit : "cover");
                if (map.get("repeat") instanceof String repeat) {
                    String normalizedRepeat = repeat.trim().toLowerCase(Locale.ROOT);
                    if (Set.of("repeat", "repeat-x", "repeat-y").contains(normalizedRepeat)) {
                        paint.put("repeat", normalizedRepeat);
                    }
                }
                if (map.get("opacity") instanceof Number opacity && Double.isFinite(opacity.doubleValue())) {
                    paint.put("opacity", clamp01(opacity.doubleValue()));
                }
                return paint;
            }
            default:
                return null;
        }
    }

    private static Map<String, Object> normalizeStroke(Object value) {
        if (value instanceof String text) {
            String color = text.trim();
            if (color.isEmpty() || "none".equalsIgnoreCase(color)) {
                return null;
            }
            Map<String, Object> stroke = new LinkedHashMap<>();
            stroke.put("color", color);
            stroke.put("width", 1d);
            return stroke;
        }
        if (!(value instanceof Map<?, ?> map)) {
            return null;
        }
        double width = map.get("width") instanceof Number n && Double.isFinite(n.doubleValue())
                ? Math.min(64d, n.doubleValue()) : 1d;
        if (width <= 0) {
            return null;
        }
        Map<String, Object> stroke = new LinkedHashMap<>();
        stroke.put("color", map.get("color") instanceof String color && !color.isBlank()
                ? color.trim() : "#1e1e1e");
        stroke.put("width", width);
        if (map.get("dash") instanceof List<?> dashList) {
            List<Double> dash = new ArrayList<>();
            for (Object item : dashList) {
                if (item instanceof Number n && Double.isFinite(n.doubleValue()) && n.doubleValue() >= 0) {
                    dash.add(n.doubleValue());
                }
                if (dash.size() >= 16) {
                    break;
                }
            }
            if (!dash.isEmpty()) {
                stroke.put("dash", dash);
            }
        }
        if (map.get("align") instanceof String align
                && Set.of("center", "inside", "outside").contains(align.trim().toLowerCase(Locale.ROOT))) {
            stroke.put("align", align.trim().toLowerCase(Locale.ROOT));
        }
        if (map.get("lineJoin") instanceof String join
                && Set.of("miter", "round", "bevel").contains(join.trim().toLowerCase(Locale.ROOT))) {
            stroke.put("lineJoin", join.trim().toLowerCase(Locale.ROOT));
        }
        if (map.get("paint") instanceof Map<?, ?> gradPaint && isGradientType(gradPaint.get("type"))) {
            Map<String, Object> normalized = normalizePaint(gradPaint);
            if (normalized != null) {
                stroke.put("paint", normalized);
            }
        }
        return stroke;
    }

    private static List<Map<String, Object>> normalizeStops(Object value) {
        List<Map<String, Object>> stops = new ArrayList<>();
        if (!(value instanceof List<?> list)) {
            return stops;
        }
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                continue;
            }
            if (!(map.get("color") instanceof String color) || color.isBlank()) {
                continue;
            }
            Map<String, Object> stop = new LinkedHashMap<>();
            double pos = map.get("pos") instanceof Number n && Double.isFinite(n.doubleValue())
                    ? clamp01(n.doubleValue()) : 0d;
            stop.put("pos", pos);
            stop.put("color", color.trim());
            if (map.get("opacity") instanceof Number opacity && Double.isFinite(opacity.doubleValue())) {
                stop.put("opacity", clamp01(opacity.doubleValue()));
            }
            stops.add(stop);
            if (stops.size() >= 16) {
                break;
            }
        }
        return stops;
    }

    private static List<Map<String, Object>> normalizeShadows(Object value) {
        List<Map<String, Object>> shadows = new ArrayList<>();
        if (!(value instanceof List<?> list)) {
            return shadows;
        }
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                continue;
            }
            if (!(map.get("color") instanceof String color) || color.isBlank()) {
                continue;
            }
            Map<String, Object> shadow = new LinkedHashMap<>();
            shadow.put("x", readNumber(map.get("x")));
            shadow.put("y", readNumber(map.get("y")));
            shadow.put("blur", Math.max(0d, readNumber(map.get("blur"))));
            shadow.put("spread", readNumber(map.get("spread")));
            shadow.put("color", color.trim());
            shadows.add(shadow);
            if (shadows.size() >= 8) {
                break;
            }
        }
        return shadows;
    }

    private static Map<String, Object> solidPaint(String color, double opacity) {
        Map<String, Object> paint = new LinkedHashMap<>();
        paint.put("type", "solid");
        paint.put("color", color);
        paint.put("opacity", opacity);
        return paint;
    }

    private static double readOpacity(Object value) {
        return value instanceof Number n && Double.isFinite(n.doubleValue()) ? clamp01(n.doubleValue()) : 1d;
    }

    private static double readNumber(Object value) {
        return value instanceof Number n && Double.isFinite(n.doubleValue()) ? n.doubleValue() : 0d;
    }

    private static double clamp01(double value) {
        if (value < 0) {
            return 0d;
        }
        return Math.min(1d, value);
    }

    private static boolean isGradientType(Object type) {
        if (!(type instanceof String text)) {
            return false;
        }
        String normalized = text.trim().toLowerCase(Locale.ROOT);
        return "linear".equals(normalized) || "radial".equals(normalized);
    }

    /** 图片地址白名单：禁止 javascript:/data:text 等可执行内容，仅允许 http(s)、相对路径、data:image */
    private static boolean isSafeImageUrl(String url) {
        if (url.isEmpty() || url.length() > 2048) {
            return false;
        }
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.startsWith("javascript:") || lower.startsWith("vbscript:")) {
            return false;
        }
        if (lower.startsWith("https://") || lower.startsWith("http://") || lower.startsWith("data:image/")) {
            return true;
        }
        return url.startsWith("/") && !url.startsWith("//");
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
            // 20261227-chenweihua STUDIO-AI-12-R1：PAGE_PATCH 草稿预览中的页面级协议载荷（缺省为空列表）
            return new PatchPayload(upserts, deletes,
                    parseMapList(preview.get("dataSources")),
                    parseMapList(preview.get("variables")),
                    parseMapList(preview.get("events")));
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

    /** 按 Studio Catalog 校验并归一生成节点；校验失败以 ServiceException 明确报错。 */
    private static AiGenerationResult normalizeGeneratedNodes(AiGenerationResult result) {
        try {
            List<AiGeneratedNode> normalized = new StudioCatalogValidator(StudioCatalogLoader.shared())
                    .validateAndNormalize(result.nodes());
            return new AiGenerationResult(result.taskType(), result.uiMode(), normalized, result.copyCandidates());
        } catch (IllegalArgumentException e) {
            throw new ServiceException("AI 生成结果校验失败: " + e.getMessage());
        }
    }

    private static void requireIdentity(String tenantId, Long userId, String action) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, action);
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
    }

    private record PatchPayload(List<Map<String, Object>> upserts, List<String> deletes,
                                List<Map<String, Object>> dataSources, List<Map<String, Object>> variables,
                                List<Map<String, Object>> events) {
        private PatchPayload {
            upserts = upserts == null ? List.of() : upserts;
            deletes = deletes == null ? List.of() : deletes;
            dataSources = dataSources == null ? List.of() : dataSources;
            variables = variables == null ? List.of() : variables;
            events = events == null ? List.of() : events;
        }
    }

    private record TargetPage(String key, String name, String role, int width, int height,
                              List<Map<String, Object>> nodes, GeneratedPageData data) {
        private TargetPage {
            data = data == null ? GeneratedPageData.EMPTY : data;
        }
    }

    private record TargetPreview(String projectName, String projectType, String description,
                                 List<TargetPage> pages, List<DraftNavigationEvent> events) {
    }
}
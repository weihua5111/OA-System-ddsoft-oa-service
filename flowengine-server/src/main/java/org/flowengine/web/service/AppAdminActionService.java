package org.flowengine.web.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.AppAdminClassifyService;
import org.flowengine.admin.application.dto.AppAdminClassifySaveDTO;
import org.flowengine.admin.application.vo.AppAdminClassifyTreeVO;
import org.flowengine.admin.domain.model.business.entity.AppAdminClassifyEntity;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.domain.app.port.AppAdminActionPort;
import org.flowengine.domain.event.AiEventOutbox;
import org.flowengine.domain.event.AiEventOutbox.OutboxMessage;
import org.flowengine.form.domain.service.AppService;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.service.impl.D2ActionSupport;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 应用管理 Action 的领域服务统一入口（APP-ADMIN）。
 *
 * <p>传统 REST（{@code AppController} /sys/form/app/* 与 {@code AppAdminClassifyController}
 * /sys/appAdminClassify/*）与 Action Gateway（{@code AppAdminActionExtension}）共用本端口：
 * 读写全部委派既有确定性应用服务（{@link AppService} / {@link AppAdminClassifyService}），
 * 不复制查询/写入逻辑、不直写 Mapper/Repository。
 *
 * <p>写操作在事务内写 {@code ai_outbox_event}（EventEnvelope，含 eventId/event/occurredAt/tenantId/
 * aggregateId/correlationId/body），失败整体回滚；权限与租户通过 {@link D2ActionSupport} /
 * {@link TenantIsolationGuard} fail-closed 校验。
 */
@Slf4j
@Service
public class AppAdminActionService implements AppAdminActionPort {

    private static final String PERM_APP_ADD = "sys:app:add";
    private static final String PERM_APP_EDIT = "sys:app:edit";
    private static final String PERM_APP_REMOVE = "sys:app:remove";
    private static final String PERM_CLASSIFY_ADD = "sys:appClassify:add";
    private static final String PERM_CLASSIFY_REMOVE = "sys:appClassify:remove";
    private static final String AGG_APP = "App";
    private static final String AGG_CLASSIFY = "AppClassify";
    private static final String DEFAULT_ORDER = "app_group asc, sort_no asc";
    private static final int DEFAULT_PAGE_NO = 1;
    private static final int DEFAULT_PAGE_SIZE = 10;

    private final AppService appService;
    private final AppAdminClassifyService classifyService;
    private final D2ActionSupport support;
    private final ObjectProvider<AiEventOutbox> outboxProvider;
    private final ObjectMapper objectMapper;

    public AppAdminActionService(
            @Qualifier("formAppService") AppService appService,
            AppAdminClassifyService classifyService,
            D2ActionSupport support,
            ObjectProvider<AiEventOutbox> outboxProvider,
            ObjectMapper objectMapper) {
        this.appService = appService;
        this.classifyService = classifyService;
        this.support = support;
        this.outboxProvider = outboxProvider;
        this.objectMapper = objectMapper;
    }

    // ==================== 应用目录 QUERY（L0，只读，无事件） ====================

    @Override
    public Map<String, Object> listApps(String appName, String appGroup, Integer appShowStatus, String order) {
        requireAuthenticatedTenant();
        String ord = blankToNull(order) == null ? DEFAULT_ORDER : order;
        List<Map<String, Object>> rows = appService.findList(appName, appGroup, appShowStatus, ord);
        Map<String, Object> out = new LinkedHashMap<>();
        // 20261228 修复：app.list.output.json 要求 success 字段，只读查询成功即 true
        out.put("success", true);
        out.put("items", rows);
        out.put("count", rows.size());
        out.put("pageNum", 1);
        out.put("pageSize", rows.size());
        out.put("dataReady", !rows.isEmpty());
        if (rows.isEmpty()) {
            out.put("notice", "暂无应用数据");
        }
        out.put("sourceRefs", List.of(sourceRef(AGG_APP, "fe_app", "app.list")));
        return out;
    }

    @Override
    public Map<String, Object> pageApps(String appName, String appGroup, Integer appShowStatus,
                                        String appType, String appIndustry, Integer pageNo, Integer pageSize,
                                        String order) {
        requireAuthenticatedTenant();
        int pn = pageNo == null || pageNo < 1 ? DEFAULT_PAGE_NO : pageNo;
        int ps = pageSize == null || pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
        String ord = blankToNull(order) == null ? DEFAULT_ORDER : order;
        Map<String, Object> page = appService.findPage(appName, appGroup, appShowStatus,
                appType, appIndustry, pn, ps, ord);
        return page == null ? new LinkedHashMap<>() : new LinkedHashMap<>(page);
    }

    @Override
    public Map<String, Object> getApp(String id) {
        requireAuthenticatedTenant();
        Map<String, Object> item = appService.findOne(id == null ? "" : id);
        Map<String, Object> safeItem = item == null ? new LinkedHashMap<>() : item;
        Map<String, Object> out = new LinkedHashMap<>();
        // 20261228 修复：app.detail.output.json 要求 success 字段
        out.put("success", true);
        out.put("item", safeItem);
        out.put("dataReady", !safeItem.isEmpty());
        if (safeItem.isEmpty()) {
            out.put("notice", "应用不存在");
        }
        out.put("sourceRefs", List.of(sourceRef(AGG_APP, "fe_app", "app.detail")));
        return out;
    }

    @Override
    public Map<String, Object> findAppsByIds(List<String> ids) {
        requireAuthenticatedTenant();
        List<Map<String, Object>> rows = ids == null || ids.isEmpty()
                ? List.of() : appService.findByIds(ids);
        List<Map<String, Object>> safeRows = rows == null ? List.of() : rows;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("items", safeRows);
        out.put("count", safeRows.size());
        out.put("dataReady", !safeRows.isEmpty());
        if (safeRows.isEmpty()) {
            out.put("notice", "暂无应用数据");
        }
        out.put("sourceRefs", List.of(sourceRef(AGG_APP, "fe_app", "app.list")));
        return out;
    }

    // ==================== 应用目录 COMMAND（L2/L4 写操作，同事务写 ai_outbox_event） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveApp(Map<String, Object> data, String requestKey, boolean dryRun) {
        Map<String, Object> payload = data == null ? new LinkedHashMap<>() : new LinkedHashMap<>(data);
        String rawId = textOf(payload.get("id"));
        boolean creating = rawId == null || rawId.isBlank();
        String tenantId = support.requirePermission(creating ? PERM_APP_ADD : PERM_APP_EDIT);

        if (creating) {
            payload.put("id", null);
        } else {
            Map<String, Object> existing = appService.findOne(rawId);
            if (existing == null || existing.isEmpty()) {
                throw new ServiceException("[APP_ADMIN_NOT_FOUND] 应用不存在");
            }
            // 更新语义：以库中现状为底、叠加本次入参的非空字段，避免 AI 局部更新把未传字段清空
            Map<String, Object> merged = new LinkedHashMap<>(existing);
            for (Map.Entry<String, Object> entry : payload.entrySet()) {
                if (entry.getValue() != null) {
                    merged.put(entry.getKey(), entry.getValue());
                }
            }
            merged.put("id", rawId);
            payload = merged;
        }

        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            Map<String, Object> preview = new LinkedHashMap<>();
            preview.put("id", rawId);
            preview.put("appName", payload.get("appName"));
            preview.put("appGroup", payload.get("appGroup"));
            preview.put("appShowStatus", payload.get("appShowStatus"));
            preview.put("linkType", payload.get("linkType"));
            return dryRunPreview(creating ? "app.create" : "app.update", rawId, preview);
        }

        R<String> saved = appService.save(payload, currentUserId(), currentUserName());
        if (saved == null || saved.getCode() != 200) {
            throw new ServiceException("[APP_ADMIN_SAVE_FAILED] "
                    + (saved == null ? "保存失败" : saved.getMsg()));
        }
        String savedId = creating ? textOf(saved.getData()) : rawId;
        if (savedId == null || savedId.isBlank()) {
            savedId = rawId;
        }
        String action = creating ? "app.create" : "app.update";
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", savedId);
        result.put("appName", payload.get("appName"));
        result.put("appGroup", payload.get("appGroup"));
        result.put("appShowStatus", payload.get("appShowStatus"));
        result.put(creating ? "created" : "updated", true);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", savedId);
        body.put("appName", payload.get("appName"));
        body.put("appGroup", payload.get("appGroup"));
        body.put("appShowStatus", payload.get("appShowStatus"));
        appendOutbox(creating ? "AppCreated" : "AppUpdated", AGG_APP,
                savedId == null ? "" : savedId, tenantId, body);
        SysD2AiProjection row = recordProjection(tenantId, action, savedId, result, key);
        return support.result(result, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteApps(List<String> ids, String requestKey, boolean dryRun) {
        String tenantId = support.requirePermission(PERM_APP_REMOVE);
        List<String> targets = normalizeStrings(ids);
        if (targets.isEmpty()) {
            throw new ServiceException("[APP_ADMIN_PARAM_REQUIRED] 请选择要删除的应用");
        }
        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            return dryRunPreview("app.delete", String.join(",", targets), Map.of("ids", targets));
        }
        boolean ok = appService.delete(targets.toArray(new String[0]));
        if (!ok) {
            throw new ServiceException("[APP_ADMIN_DELETE_FAILED] 删除失败");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ids", targets);
        result.put("deleted", true);
        result.put("count", targets.size());
        for (String id : targets) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("id", id);
            body.put("logicalDelete", true);
            appendOutbox("AppDeleted", AGG_APP, id, tenantId, body);
        }
        SysD2AiProjection row = recordProjection(tenantId, "app.delete", String.join(",", targets), result, key);
        return support.result(result, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateAppStatus(String id, Integer appShowStatus, String requestKey, boolean dryRun) {
        String tenantId = support.requirePermission(PERM_APP_EDIT);
        if (id == null || id.isBlank()) {
            throw new ServiceException("[APP_ADMIN_PARAM_REQUIRED] 缺少必填参数: id");
        }
        if (appShowStatus == null || (appShowStatus != 0 && appShowStatus != 1)) {
            throw new ServiceException("[APP_ADMIN_PARAM_INVALID] appShowStatus 只能为 0 或 1");
        }
        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            Map<String, Object> preview = new LinkedHashMap<>();
            preview.put("id", id);
            preview.put("appShowStatus", appShowStatus);
            return dryRunPreview("app.status", id, preview);
        }
        Map<String, Object> existing = appService.findOne(id);
        if (existing == null || existing.isEmpty()) {
            throw new ServiceException("[APP_ADMIN_NOT_FOUND] 应用不存在");
        }
        Map<String, Object> merged = new LinkedHashMap<>(existing);
        merged.put("appShowStatus", appShowStatus);
        R<String> saved = appService.save(merged, currentUserId(), currentUserName());
        if (saved == null || saved.getCode() != 200) {
            throw new ServiceException("[APP_ADMIN_SAVE_FAILED] "
                    + (saved == null ? "保存失败" : saved.getMsg()));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("appShowStatus", appShowStatus);
        result.put("updated", true);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", id);
        body.put("appShowStatus", appShowStatus);
        appendOutbox("AppStatusChanged", AGG_APP, id, tenantId, body);
        SysD2AiProjection row = recordProjection(tenantId, "app.status", id, result, key);
        return support.result(result, row, false);
    }

    // ==================== 应用分类 QUERY（L0，只读，无事件） ====================

    @Override
    public Map<String, Object> listClassifies() {
        requireAuthenticatedTenant();
        List<AppAdminClassifyEntity> rows = classifyService.list();
        List<AppAdminClassifyEntity> safeRows = rows == null ? List.of() : rows;
        Map<String, Object> out = new LinkedHashMap<>();
        // 20261228 修复：app.classify.list.output.json 要求 success 字段
        out.put("success", true);
        out.put("items", safeRows);
        out.put("count", safeRows.size());
        out.put("pageNum", 1);
        out.put("pageSize", safeRows.size());
        out.put("dataReady", !safeRows.isEmpty());
        if (safeRows.isEmpty()) {
            out.put("notice", "暂无分类数据");
        }
        out.put("sourceRefs", List.of(sourceRef(AGG_CLASSIFY, "sys_app_admin_classify", "app.classify.list")));
        return out;
    }

    @Override
    public Map<String, Object> getClassifyTree() {
        requireAuthenticatedTenant();
        List<AppAdminClassifyTreeVO> tree = classifyService.getTree();
        List<AppAdminClassifyTreeVO> safeTree = tree == null ? List.of() : tree;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("items", safeTree);
        out.put("count", safeTree.size());
        out.put("dataReady", !safeTree.isEmpty());
        if (safeTree.isEmpty()) {
            out.put("notice", "暂无分类数据");
        }
        out.put("sourceRefs", List.of(sourceRef(AGG_CLASSIFY, "sys_app_admin_classify", "app.classify.list")));
        return out;
    }

    @Override
    public Map<String, Object> getClassify(Long id) {
        requireAuthenticatedTenant();
        AppAdminClassifyEntity entity = id == null ? null : classifyService.getById(id);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("item", entity);
        out.put("dataReady", entity != null);
        if (entity == null) {
            out.put("notice", "分类不存在");
        }
        out.put("sourceRefs", List.of(sourceRef(AGG_CLASSIFY, "sys_app_admin_classify", "app.classify.list")));
        return out;
    }

    @Override
    public Map<String, Object> listClassifiesByIds(List<Long> ids) {
        requireAuthenticatedTenant();
        List<AppAdminClassifyEntity> rows = classifyService.listByIds(ids);
        List<AppAdminClassifyEntity> safeRows = rows == null ? List.of() : rows;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("items", safeRows);
        out.put("count", safeRows.size());
        out.put("dataReady", !safeRows.isEmpty());
        if (safeRows.isEmpty()) {
            out.put("notice", "暂无分类数据");
        }
        out.put("sourceRefs", List.of(sourceRef(AGG_CLASSIFY, "sys_app_admin_classify", "app.classify.list")));
        return out;
    }

    // ==================== 应用分类 COMMAND（L2/L4 写操作，同事务写 ai_outbox_event） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveClassify(Map<String, Object> data, String requestKey, boolean dryRun) {
        String tenantId = support.requirePermission(PERM_CLASSIFY_ADD);
        Map<String, Object> payload = data == null ? new LinkedHashMap<>() : new LinkedHashMap<>(data);
        Long rawId = longOf(payload.get("id"));
        AppAdminClassifyEntity before = rawId == null ? null : classifyService.getById(rawId);
        boolean creating = rawId == null || before == null;
        if (!creating) {
            // 更新语义：以库中现状为底、叠加本次入参的非空字段，避免 AI 局部更新把未传字段清空
            Map<String, Object> merged = objectMapper.convertValue(before,
                    new TypeReference<Map<String, Object>>() { });
            merged.remove("classifyName");
            merged.remove("name");
            merged.remove("code");
            for (Map.Entry<String, Object> entry : payload.entrySet()) {
                if (entry.getValue() != null) {
                    merged.put(entry.getKey(), entry.getValue());
                }
            }
            merged.put("id", rawId);
            payload = merged;
        }
        AppAdminClassifySaveDTO dto = objectMapper.convertValue(payload, AppAdminClassifySaveDTO.class);
        if (dto.getGroupName() == null || dto.getGroupName().isBlank()) {
            throw new ServiceException("[APP_ADMIN_PARAM_REQUIRED] 分类名称不能为空");
        }
        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            Map<String, Object> preview = new LinkedHashMap<>();
            preview.put("id", dto.getId());
            preview.put("groupName", dto.getGroupName());
            preview.put("parentId", dto.getParentId());
            preview.put("sort", dto.getSort());
            return dryRunPreview("app.classify.save", dto.getId() == null ? null : String.valueOf(dto.getId()), preview);
        }
        Long savedId = classifyService.save(dto);
        if (savedId == null) {
            savedId = dto.getId();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", savedId);
        result.put("groupName", dto.getGroupName());
        result.put("saved", true);
        result.put("created", creating);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", savedId == null ? null : String.valueOf(savedId));
        body.put("groupName", dto.getGroupName());
        body.put("parentId", dto.getParentId());
        body.put("classifyCode", dto.getClassifyCode());
        appendOutbox("AppClassifySaved", AGG_CLASSIFY,
                savedId == null ? "" : String.valueOf(savedId), tenantId, body);
        SysD2AiProjection row = recordProjection(tenantId, "app.classify.save",
                savedId == null ? null : String.valueOf(savedId), result, key);
        return support.result(result, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteClassify(Long id, String requestKey, boolean dryRun) {
        String tenantId = support.requirePermission(PERM_CLASSIFY_REMOVE);
        if (id == null) {
            throw new ServiceException("[APP_ADMIN_PARAM_REQUIRED] 缺少必填参数: id");
        }
        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            return dryRunPreview("app.classify.delete", String.valueOf(id), Map.of("id", id));
        }
        boolean ok = classifyService.delete(id);
        if (!ok) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", id);
            result.put("deleted", false);
            return result;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("deleted", true);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", String.valueOf(id));
        body.put("logicalDelete", true);
        appendOutbox("AppClassifyDeleted", AGG_CLASSIFY, String.valueOf(id), tenantId, body);
        SysD2AiProjection row = recordProjection(tenantId, "app.classify.delete", String.valueOf(id), result, key);
        return support.result(result, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteClassifies(List<Long> ids, String requestKey, boolean dryRun) {
        String tenantId = support.requirePermission(PERM_CLASSIFY_REMOVE);
        List<Long> targets = normalizeLongs(ids);
        if (targets.isEmpty()) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("ids", List.of());
            result.put("deleted", false);
            result.put("count", 0);
            return result;
        }
        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            return dryRunPreview("app.classify.delete",
                    String.join(",", targets.stream().map(String::valueOf).toList()),
                    Map.of("ids", targets));
        }
        boolean ok = classifyService.deleteBatch(targets);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ids", targets);
        result.put("deleted", ok);
        result.put("count", targets.size());
        if (!ok) {
            return result;
        }
        for (Long id : targets) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("id", String.valueOf(id));
            body.put("logicalDelete", true);
            appendOutbox("AppClassifyDeleted", AGG_CLASSIFY, String.valueOf(id), tenantId, body);
        }
        SysD2AiProjection row = recordProjection(tenantId, "app.classify.delete",
                String.join(",", targets.stream().map(String::valueOf).toList()), result, key);
        return support.result(result, row, false);
    }

    // ==================== 内部工具：鉴权 / Outbox / 幂等 ====================

    /** 读动作口径与经典 GET/POST 读端点一致：登录用户可读，租户上下文必须存在。 */
    private String requireAuthenticatedTenant() {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[APP_ADMIN_UNAUTHENTICATED] 未登录用户不能访问应用管理能力");
        }
        return TenantIsolationGuard.requireTenantId();
    }

    private String currentUserId() {
        String actor = support.actorId() == null ? null : String.valueOf(support.actorId());
        if (actor != null && !actor.isBlank()) {
            return actor;
        }
        try {
            String userId = LoginHelper.getUserIdStr();
            if (userId != null && !userId.isBlank()) {
                return userId;
            }
        } catch (Exception ignored) {
            // 由上层登录态校验兜底，此处仅取审计主体标识
        }
        return "system";
    }

    private String currentUserName() {
        try {
            String username = LoginHelper.getUsername();
            return username == null ? "" : username;
        } catch (Exception e) {
            return "";
        }
    }

    private SysD2AiProjection recordProjection(String tenantId, String action, String bizRef,
                                               Map<String, Object> result, String key) {
        if (key == null) {
            return null;
        }
        return support.record(tenantId, support.actorId(), action, bizRef, support.writeJson(result), key);
    }

    private void appendOutbox(String eventType, String aggregateType, String aggregateId,
                              String tenantId, Map<String, Object> body) {
        AiEventOutbox outbox = outboxProvider == null ? null : outboxProvider.getIfAvailable();
        if (outbox == null) {
            throw new ServiceException("[APP_ADMIN_OUTBOX_UNAVAILABLE] Outbox 未装配，写操作拒绝提交");
        }
        String eventId = UUID.randomUUID().toString();
        String trace = MDC.get("traceId");
        String correlationId = trace == null || trace.isBlank() ? eventId : trace;
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("event", eventType);
        envelope.put("occurredAt", LocalDateTime.now().toString());
        envelope.put("tenantId", tenantId);
        envelope.put("aggregateId", aggregateId);
        envelope.put("correlationId", correlationId);
        if (trace != null && !trace.isBlank()) {
            envelope.put("traceId", trace);
        }
        envelope.put("body", body);
        String json;
        try {
            json = objectMapper.writeValueAsString(envelope);
        } catch (Exception e) {
            throw new ServiceException("[APP_ADMIN_EVENT_SERIALIZE_FAILED] Outbox 事件序列化失败: " + eventType);
        }
        outbox.append(new OutboxMessage(eventId, eventType, aggregateType, aggregateId,
                tenantId, aggregateId, json));
    }

    private static Map<String, Object> dryRunPreview(String action, String targetId, Map<String, Object> args) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dryRun", true);
        out.put("valid", true);
        out.put("action", action);
        out.put("targetId", targetId);
        out.put("args", args);
        out.put("applied", false);
        return out;
    }

    private static Map<String, Object> sourceRef(String objectType, String table, String action) {
        Map<String, Object> ref = new LinkedHashMap<>();
        ref.put("objectType", objectType);
        ref.put("table", table);
        ref.put("action", action);
        return ref;
    }

    private static List<String> normalizeStrings(List<String> ids) {
        if (ids == null) {
            return List.of();
        }
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (String id : ids) {
            if (id != null && !id.isBlank()) {
                out.add(id.trim());
            }
        }
        return new ArrayList<>(out);
    }

    private static List<Long> normalizeLongs(List<Long> ids) {
        if (ids == null) {
            return List.of();
        }
        LinkedHashSet<Long> out = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null) {
                out.add(id);
            }
        }
        return new ArrayList<>(out);
    }

    private static String textOf(Object value) {
        if (value == null) {
            return null;
        }
        String s = String.valueOf(value).trim();
        return s.isEmpty() ? null : s;
    }

    private static Long longOf(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        String s = String.valueOf(value).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            throw new ServiceException("[APP_ADMIN_PARAM_INVALID] 字段必须为数字: " + s);
        }
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String trimToNull(String value) {
        return blankToNull(value);
    }
}

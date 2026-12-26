package org.flowengine.web.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.configuration.application.configuration.service.SystemConfigApplicationService;
import org.flowengine.filemanager.application.filemanager.service.FeFileQueryService;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.service.impl.D2ActionSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 帮文库 Action 的领域服务统一入口（20261226-chenweihua）：
 * 配置走 SystemConfigApplicationService（KV help_docs_config），文档走 FeFileQueryService（真实表 fe_file_manager），
 * 不复制任何取数/鉴权口径，不直写表。
 *
 * <p>写操作复用 D2ActionSupport 的幂等投影与 Outbox 标准事件；
 * 读操作返回 {@code {items, count, pageNum, pageSize}} 结构。
 */
@Service
@RequiredArgsConstructor
public class HelpDocsActionService implements HelpDocsActionPort {

    private static final String PERM_CONFIG_READ = "system:config:list";
    private static final String PERM_CONFIG_SAVE = "system:config:edit";
    private static final String PERM_DOC_LIST = "workbench:file:list";
    private static final String ACTION_SAVE = "helpdocs.config.save";
    private static final String EVENT_CONFIG_SAVED = "HelpDocsConfigSaved";
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final SystemConfigApplicationService configService;
    private final FeFileQueryService fileQueryService;
    private final D2ActionSupport support;

    @Override
    public Map<String, Object> getConfig() {
        support.requirePermission(PERM_CONFIG_READ);
        Map<String, Object> config = configService.findHelpDocs();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("item", config == null ? new LinkedHashMap<>() : config);
        return out;
    }

    @Override
    public Map<String, Object> listDocs(Long folderId, String keyword, String fileType,
                                        Integer pageNo, Integer pageSize, Integer limit) {
        String tenantId = support.requirePermission(PERM_DOC_LIST);
        String userId = String.valueOf(support.actorId());
        int num = pageNo == null || pageNo < 1 ? 1 : pageNo;
        int size = pageSize == null || pageSize < 1 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);

        if (folderId != null) {
            int deepLimit = limit == null || limit < 1 ? 200 : Math.min(limit, 500);
            List<Map<String, Object>> rows = fileQueryService.findDescendantFiles(folderId, userId, deepLimit);
            return pageResult(rows, rows == null ? 0 : rows.size(), 1, deepLimit, tenantId);
        }
        String kw = blankToNull(keyword);
        String type = blankToNull(fileType);
        if (kw != null || type != null) {
            Map<String, Object> map = fileQueryService.searchAllFiles(kw, type, userId, num, size);
            return pageResult(nonNullList(map.get("list")), numberAsLong(map.get("total")), num, size, tenantId);
        }
        Map<String, Object> map = fileQueryService.findRootFiles(userId, "0", num, size);
        return pageResult(nonNullList(map.get("list")), numberAsLong(map.get("total")), num, size, tenantId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveConfig(Map<String, Object> config, String requestKey) {
        String tenantId = support.requirePermission(PERM_CONFIG_SAVE);
        Map<String, Object> body = config == null ? new LinkedHashMap<>() : config;
        String key = resolveKey(requestKey, body);
        SysD2AiProjection replay = support.findReplay(tenantId, key);
        if (replay != null) {
            return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        }
        boolean ok = configService.saveHelpDocs(body, String.valueOf(support.actorId()));
        if (!ok) {
            throw new ServiceException("[HELPDOCS_SAVE_FAILED] 保存帮文库配置失败");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("saved", true);
        result.put("config", configService.findHelpDocs());
        // Outbox 事件 HelpDocsConfigSaved 由 Action Gateway 按 Manifest events 统一发布，
        // 这里不再 appendEvent，避免同一请求写入两条 Outbox（20261227-chenweihua）
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION_SAVE, "help_docs_config",
                support.writeJson(result), key);
        return support.result(result, row, false);
    }

    // ==================== 内部工具 ====================

    private static String resolveKey(String explicit, Map<String, Object> args) {
        if (explicit != null && !explicit.isBlank()) {
            return explicit.trim();
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(String.valueOf(args).getBytes(StandardCharsets.UTF_8));
            return "ai:" + ACTION_SAVE + ":" + HexFormat.of().formatHex(digest).substring(0, 24);
        } catch (Exception e) {
            throw new ServiceException("[HELPDOCS_KEY_DERIVE_FAILED] 幂等键派生失败");
        }
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> nonNullList(Object value) {
        return value instanceof List<?> list ? (List<Map<String, Object>>) list : List.of();
    }

    private static long numberAsLong(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    private static Map<String, Object> pageResult(List<?> rows, long total, int pageNum, int pageSize,
                                                  String tenantId) {
        List<?> safeRows = rows == null ? List.of() : rows;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", safeRows);
        out.put("count", total);
        out.put("pageNum", pageNum);
        out.put("pageSize", pageSize);
        return out;
    }
}

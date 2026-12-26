package org.flowengine.web.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.dataquery.application.dto.QueryResultVO;
import org.flowengine.dataquery.application.service.DataQueryManageService;
import org.flowengine.dataquery.application.service.DataQueryOpenService;
import org.flowengine.dataquery.domain.common.PageResult;
import org.flowengine.dataquery.domain.value.QueryCondition;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.service.impl.D2ActionSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据查询 Action 的领域服务统一入口（20261226-chenweihua）：
 * 配置列表/详情/启停走 DataQueryManageService，公开查询走 DataQueryOpenService，
 * 不复制业务规则、不改状态机、不直写表。
 */
@Service
@RequiredArgsConstructor
public class DataQueryActionService implements DataQueryActionPort {

    private static final String PERM_LIST = "dataquery:manage:list";
    private static final String PERM_DETAIL = "dataquery:manage:query";
    private static final String PERM_EDIT = "dataquery:manage:edit";
    private static final String ACTION_STATUS = "dataquery.config.status";
    private static final String EVENT_STATUS_CHANGED = "DataQueryStatusChanged";
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final DataQueryManageService manageService;
    private final DataQueryOpenService openService;
    private final D2ActionSupport support;

    @Override
    public Map<String, Object> listConfigs(String keyword, Integer pageNum, Integer pageSize) {
        support.requirePermission(PERM_LIST);
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        PageResult<?> page = manageService.page(num, size, blankToNull(keyword));
        List<?> rows = page == null || page.getRows() == null ? List.of() : page.getRows();
        long total = page == null ? rows.size() : page.getTotal();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", rows);
        out.put("count", total);
        out.put("pageNum", num);
        out.put("pageSize", size);
        return out;
    }

    @Override
    public Map<String, Object> getConfigDetail(String id) {
        support.requirePermission(PERM_DETAIL);
        if (id == null || id.isBlank()) {
            throw new ServiceException("[DATAQUERY_PARAM_REQUIRED] 缺少必填参数: id");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("item", manageService.detail(id.trim()));
        return out;
    }

    @Override
    public Map<String, Object> runQuery(String code, List<Map<String, Object>> conditions) {
        support.requirePermission(PERM_LIST);
        if (code == null || code.isBlank()) {
            throw new ServiceException("[DATAQUERY_PARAM_REQUIRED] 缺少必填参数: code");
        }
        List<QueryCondition> parsed = new ArrayList<>();
        if (conditions != null) {
            for (Map<String, Object> item : conditions) {
                if (item == null) {
                    continue;
                }
                Integer idx = toInt(item.get("idx"));
                String value = item.get("value") == null ? null : String.valueOf(item.get("value"));
                parsed.add(new QueryCondition(idx, value));
            }
        }
        QueryResultVO result = openService.query(code.trim(), parsed, support.actorId(), clientIp());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("item", result);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> changeStatus(String id, String status, String requestKey) {
        String tenantId = support.requirePermission(PERM_EDIT);
        if (id == null || id.isBlank()) {
            throw new ServiceException("[DATAQUERY_PARAM_REQUIRED] 缺少必填参数: id");
        }
        if (status == null || status.isBlank()) {
            throw new ServiceException("[DATAQUERY_PARAM_REQUIRED] 缺少必填参数: status");
        }
        String configId = id.trim();
        String nextStatus = status.trim();
        String key = resolveKey(requestKey, configId, nextStatus);
        SysD2AiProjection replay = support.findReplay(tenantId, key);
        if (replay != null) {
            return support.result(support.readJson(replay.getPayloadJson()), replay, true);
        }
        manageService.changeStatus(configId, nextStatus);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", configId);
        result.put("status", nextStatus);
        result.put("saved", true);
        // Outbox 事件 DataQueryStatusChanged 由 Action Gateway 按 Manifest events 统一发布，
        // 这里不再 appendEvent，避免同一请求写入两条 Outbox（20261227-chenweihua）
        SysD2AiProjection row = support.record(tenantId, support.actorId(), ACTION_STATUS, configId,
                support.writeJson(result), key);
        return support.result(result, row, false);
    }

    // ==================== 内部工具 ====================

    private static String clientIp() {
        try {
            String ip = ServletUtils.getClientIP();
            return ip == null || ip.isBlank() ? "127.0.0.1" : ip;
        } catch (Exception ignored) {
            return "127.0.0.1";
        }
    }

    private static Integer toInt(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("[DATAQUERY_PARAM_INVALID] 条件列下标必须为数字: " + value);
        }
    }

    private static String resolveKey(String explicit, String id, String status) {
        if (explicit != null && !explicit.isBlank()) {
            return explicit.trim();
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((id + "|" + status).getBytes(StandardCharsets.UTF_8));
            return "ai:" + ACTION_STATUS + ":" + HexFormat.of().formatHex(digest).substring(0, 24);
        } catch (Exception e) {
            throw new ServiceException("[DATAQUERY_KEY_DERIVE_FAILED] 幂等键派生失败");
        }
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

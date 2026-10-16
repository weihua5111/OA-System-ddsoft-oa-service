package org.flowengine.workflow.application.workflow.service;

import cn.hutool.http.HttpRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.LedgerColumnDTO;
import org.flowengine.workflow.application.workflow.dto.LedgerDataQueryDTO;
import org.flowengine.workflow.application.workflow.dto.LedgerDataResponseDTO;
import org.flowengine.workflow.domain.model.definition.FlowLedgerConfig;
import org.flowengine.workflow.domain.repository.FlowLedgerConfigRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 台账数据服务 - 对应 flowsvc 的 FlowLedgerDataService
 */
@Service
@RequiredArgsConstructor
public class FlowLedgerDataService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FlowLedgerDataService.class);

    private final FlowLedgerConfigRepository configRepository;
    private final ObjectMapper objectMapper;

    /**
     * 20261013-可靠性整改(T2)：调用外部台账 API 的读超时（毫秒）。
     * <p>推导：改造前用的是 hutool 单参版 {@code HttpUtil.get(url)}，它内部取
     * {@code HttpGlobalConfig.getTimeout()}，而该全局默认值是 {@code -1}，
     * 即<b>不设超时</b>——下游不响应时会一直占住线程（虚拟线程下会拖垮整个用例流程）。
     * 这里取 5s，与本仓 {@code DataOperationApplicationService} 的同类远程调用量级一致：
     * 足够容纳台账接口的正常响应，又不会无限期挂起。
     */
    private static final int REMOTE_TIMEOUT_MS = 5000;

    /**
     * 查询台账数据
     * 对应 flowsvc 的 /api/flow/ledger/data/list
     */
    public LedgerDataResponseDTO queryLedgerData(LedgerDataQueryDTO query) {
        log.info("查询台账数据: ledgerUrl={}, userId={}", query.getLedgerUrl(), query.getUserId());

        try {
            // 1. 根据ledgerUrl获取台账配置
            FlowLedgerConfig config = getConfigByLedgerUrl(query.getLedgerUrl());
            if (config == null) {
                throw new WorkflowBusinessException("台账配置不存在");
            }

            // 2. 获取列配置
            List<LedgerColumnDTO> columns = getColumnsFromConfig(config);

            // 3. 根据数据源类型查询数据
            List<Map<String, Object>> data;
            if (config.getDataSourceType() == 1) {
                // SQL数据源
                data = queryBySql(config.getDataSource(), query);
            } else if (config.getDataSourceType() == 2) {
                // API数据源
                data = queryByApi(config.getDataSource(), query);
            } else {
                data = new ArrayList<>();
            }

            // 4. 检查权限
            Map<String, Boolean> permission = checkPermissionInternal(query.getLedgerUrl(), query.getUserId());

            log.info("查询台账数据成功: total={}", data.size());

            return new LedgerDataResponseDTO(
                (long) data.size(),
                data,
                permission,
                columns
            );

        } catch (WorkflowBusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("查询台账数据失败: {}", e.getMessage(), e);
            throw new WorkflowBusinessException("查询台账数据失败: " + e.getMessage());
        }
    }

    /**
     * 检查用户权限
     * 对应 flowsvc 的 /api/flow/ledger/data/checkPermission
     */
    public Map<String, Boolean> checkPermission(String ledgerUrl, String userId) {
        log.info("检查台账权限: ledgerUrl={}, userId={}", ledgerUrl, userId);
        return checkPermissionInternal(ledgerUrl, userId);
    }

    /**
     * 根据ledgerUrl获取台账配置
     * <p>
     * 2026-10-16：台账配置已改为按 (flow_id, proc_version) 唯一，但台账 URL 里只有
     * {@code procId=}（即 flowId），不带版本号。原先调用已废弃的
     * {@code selectByFlowId(flowId)} 会固定落到 V1，用户在 V2 及之后版本配的台账
     * 在运行时永远读不到（表现为"配了台账，页面却按 V1 的列渲染"）。
     * <p>
     * 这里改为取该流程下 {@code proc_version} 最大的一行，即当前生效版本；
     * 结果确定（不再依赖无序的 LIMIT 1），且比固定 V1 更贴近"用最新配置"的预期。
     */
    private FlowLedgerConfig getConfigByLedgerUrl(String ledgerUrl) {
        if (ledgerUrl != null && ledgerUrl.contains("procId=")) {
            String procId = extractParam(ledgerUrl, "procId");
            if (procId != null) {
                List<FlowLedgerConfig> configs = configRepository.findByFlowIdList(procId);
                if (configs == null || configs.isEmpty()) {
                    return null;
                }
                return configs.stream()
                        .max(Comparator.comparing(c -> c.getProcVersion() == null
                                ? Integer.MIN_VALUE : c.getProcVersion()))
                        .orElse(null);
            }
        }
        return null;
    }

    private String extractParam(String url, String paramName) {
        if (url == null) return null;
        String[] params = url.split("&");
        for (String param : params) {
            String[] kv = param.split("=");
            if (kv.length == 2 && kv[0].equals(paramName)) {
                return kv[1];
            }
        }
        return null;
    }

    private List<LedgerColumnDTO> getColumnsFromConfig(FlowLedgerConfig config) {
        List<LedgerColumnDTO> columns = new ArrayList<>();

        if (config.getFieldMapping() != null && !config.getFieldMapping().isEmpty()) {
            try {
                JsonNode mapping = objectMapper.readTree(config.getFieldMapping());
                if (mapping.isArray()) {
                    for (JsonNode col : mapping) {
                        String fieldName = getTextValue(col, "fieldName");
                        String columnTitle = getTextValue(col, "columnTitle");
                        Integer columnWidth = getIntValue(col, "columnWidth");
                        String align = getTextValue(col, "align");
                        Boolean sortable = getBoolValue(col, "sortable");
                        Boolean searchable = getBoolValue(col, "searchable");
                        String formatter = getTextValue(col, "formatter");

                        LedgerColumnDTO dto = new LedgerColumnDTO(
                            fieldName, columnTitle, columnWidth, align, sortable, searchable, formatter
                        );
                        columns.add(dto);
                    }
                }
            } catch (Exception e) {
                log.warn("解析列配置失败: {}", e.getMessage());
            }
        }

        return columns;
    }

    private String getTextValue(JsonNode node, String field) {
        JsonNode n = node.get(field);
        return n != null ? n.asText() : null;
    }

    private Integer getIntValue(JsonNode node, String field) {
        JsonNode n = node.get(field);
        return n != null ? n.asInt() : null;
    }

    private Boolean getBoolValue(JsonNode node, String field) {
        JsonNode n = node.get(field);
        return n != null ? n.asBoolean() : null;
    }

    /**
     * 通过SQL查询数据
     */
    private List<Map<String, Object>> queryBySql(String sql, LedgerDataQueryDTO query) {
        log.info("通过SQL查询台账数据");
        return new ArrayList<>();
    }

    /**
     * 通过API查询数据
     */
    private List<Map<String, Object>> queryByApi(String apiUrl, LedgerDataQueryDTO query) {
        log.info("通过API查询台账数据: {}", apiUrl);

        try {
            String response = HttpRequest.get(apiUrl).timeout(REMOTE_TIMEOUT_MS).execute().body();
            if (response != null && !response.isEmpty()) {
                JsonNode json = objectMapper.readTree(response);
                if (json.has("list")) {
                    return objectMapper.convertValue(json.get("list"), List.class);
                } else if (json.has("data")) {
                    JsonNode data = json.get("data");
                    if (data.isArray()) {
                        return objectMapper.convertValue(data, List.class);
                    }
                }
            }
        } catch (Exception e) {
            log.error("通过API查询台账数据失败: {}", e.getMessage());
        }

        return new ArrayList<>();
    }

    /**
     * 检查权限内部方法
     */
    private Map<String, Boolean> checkPermissionInternal(String ledgerUrl, String userId) {
        Map<String, Boolean> permission = new HashMap<>();
        permission.put("canView", true);
        permission.put("canExport", true);
        permission.put("canEdit", false);
        return permission;
    }
}

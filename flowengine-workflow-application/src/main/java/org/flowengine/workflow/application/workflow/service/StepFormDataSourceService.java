package org.flowengine.workflow.application.workflow.service;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SsrfGuard;
import org.flowengine.workflow.application.workflow.dto.StepFormDataSourceDTO;
import org.flowengine.workflow.application.workflow.util.SqlSelectGuard;
import org.flowengine.workflow.domain.gateway.StepFormSqlQueryGateway;
import org.flowengine.workflow.domain.model.form.StepFormDataSource;
import org.flowengine.workflow.domain.model.form.SysDictData;
import org.flowengine.workflow.domain.repository.StepFormDataSourceRepository;
import org.flowengine.workflow.domain.repository.SysDictDataRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class StepFormDataSourceService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(StepFormDataSourceService.class);

    /** 单次数据源查询的最大返回行数（SQL 侧补 LIMIT，API 侧截断），防止下拉框一次拉全表。 */
    private static final int MAX_QUERY_ROWS = 1000;

    /** API 数据源单次请求超时（毫秒）。 */
    private static final int API_TIMEOUT_MILLIS = 5000;

    /** API 数据源响应体上限（1 MiB），避免把大响应整体读进内存并回显。 */
    private static final int MAX_RESPONSE_BYTES = 1024 * 1024;

    private final StepFormDataSourceRepository dataSourceRepository;
    private final ObjectMapper objectMapper;

    /**
     * 步骤表单自定义 SQL 数据源查询网关（domain 端口）。
     *
     * 20261015-P1-5b：原先本类注入 JdbcTemplate 直接执行「流程设计者配置的 SQL」，
     * 属架构审计 P1-5 点名的应用层持有 JDBC 细节。SQL 执行与字典兜底查询整体下移到
     * infrastructure 适配器，本类只保留「解析配置 / 参数化 / 结果整形」这些业务逻辑。
     */
    private final StepFormSqlQueryGateway stepFormSqlQueryGateway;

    @Autowired(required = false)
    private SysDictDataRepository sysDictDataRepository;

    public List<StepFormDataSourceDTO> getDataSourcesByStepId(String stepId) {
        log.info("查询步骤数据源: stepId={}", stepId);
        List<StepFormDataSource> list = dataSourceRepository.selectByStepId(stepId);
        return list.stream().map(this::convertToDTO).toList();
    }

    public List<StepFormDataSourceDTO> getDataSourcesByProcId(String procId) {
        log.info("查询流程数据源: procId={}", procId);
        List<StepFormDataSource> list = dataSourceRepository.selectByProcId(procId);
        return list.stream().map(this::convertToDTO).toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveDataSource(StepFormDataSourceDTO dto) {
        log.info("保存数据源: stepId={}, name={}", dto.getStepId(), dto.getName());

        // 安全加固（M-02）：设计期就把「非只读 SQL / 内网地址」挡在入库之前，
        // 让设计者当场看到明确报错，而不是等到运行期静默返回空列表。
        assertSourceConfigSafe(dto);

        StepFormDataSource entity = convertToEntity(dto);

        if (dto.getDataSourceId() == null || dto.getDataSourceId().isEmpty()) {
            entity.setDataSourceId(UUID.randomUUID().toString());
            entity.setCreateTime(LocalDateTime.now());
            dataSourceRepository.insertDataSource(entity);
        } else {
            dataSourceRepository.updateDataSource(entity);
        }

        log.info("数据源保存成功: dataSourceId={}", entity.getDataSourceId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void batchSaveDataSource(String stepId, List<StepFormDataSourceDTO> dataSources) {
        log.info("批量保存数据源: stepId={}, count={}", stepId, dataSources.size());

        List<StepFormDataSource> oldList = dataSourceRepository.selectByStepId(stepId);
        for (StepFormDataSource old : oldList) {
            dataSourceRepository.deleteByDataSourceId(old.getDataSourceId());
        }

        for (StepFormDataSourceDTO dto : dataSources) {
            dto.setStepId(stepId);
            saveDataSource(dto);
        }

        log.info("批量保存数据源完成: stepId={}", stepId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteDataSource(String dataSourceId) {
        log.info("删除数据源: dataSourceId={}", dataSourceId);
        dataSourceRepository.deleteByDataSourceId(dataSourceId);
    }

    private StepFormDataSourceDTO convertToDTO(StepFormDataSource po) {
        if (po == null) return null;
        StepFormDataSourceDTO dto = new StepFormDataSourceDTO();
        dto.setDataSourceId(po.getDataSourceId());
        dto.setStepId(po.getStepId());
        dto.setProcId(po.getProcId());
        dto.setName(po.getName());
        dto.setSourceType(po.getSourceType());
        dto.setSourceValue(po.getSourceValue());
        dto.setSourceConfig(po.getSourceConfig());
        dto.setMultiple(po.getMultiple());
        dto.setRequired(po.getRequired());
        return dto;
    }

    private StepFormDataSource convertToEntity(StepFormDataSourceDTO dto) {
        StepFormDataSource entity = new StepFormDataSource();
        entity.setDataSourceId(dto.getDataSourceId());
        entity.setStepId(dto.getStepId());
        entity.setProcId(dto.getProcId());
        entity.setName(dto.getName());
        entity.setSourceType(dto.getSourceType());
        entity.setSourceValue(dto.getSourceValue());
        entity.setSourceConfig(dto.getSourceConfig());
        entity.setMultiple(dto.getMultiple() != null ? dto.getMultiple() : 0);
        entity.setRequired(dto.getRequired() != null ? dto.getRequired() : 0);
        return entity;
    }

    /**
     * 保存前的配置安全校验（M-02）。
     *
     * <p>按 {@code sourceType} 分派到对应的校验器：
     * <ul>
     *   <li>1 / 4（自定义 SQL、SQL-字典混合）：必须单条只读 SELECT；</li>
     *   <li>2（HTTP API）：目标地址必须通过 SSRF 守卫；</li>
     *   <li>3（系统字典）：只引用字典类型，无外部输入，不校验。</li>
     * </ul>
     * 校验失败抛 {@link ServiceException}，由全局异常处理转成带原因的失败响应，
     * 设计者能当场看到「为什么存不进去」，而不是运行期静默返回空列表。
     */
    private void assertSourceConfigSafe(StepFormDataSourceDTO dto) {
        String sourceType = dto.getSourceType() != null ? String.valueOf(dto.getSourceType()) : "1";
        String sourceValue = dto.getSourceValue();
        if (sourceValue == null || sourceValue.isBlank()) {
            // 空配置在运行期走兜底分支（返回空列表），不构成安全风险，放行以兼容草稿态
            return;
        }
        try {
            switch (sourceType) {
                case "2" -> SsrfGuard.assertUrlAllowed(sourceValue);
                case "3" -> {
                    // 字典类型标识，无 SQL / URL
                }
                case "4" -> {
                    JsonNode config = objectMapper.readTree(sourceValue);
                    JsonNode sqlNode = config.get("sql");
                    if (sqlNode == null || sqlNode.isNull() || sqlNode.asText().isBlank()) {
                        throw new IllegalArgumentException("SQL-字典配置缺少 sql 字段");
                    }
                    SqlSelectGuard.assertReadOnlySelect(sqlNode.asText());
                }
                default -> SqlSelectGuard.assertReadOnlySelect(sourceValue);
            }
        } catch (ServiceException e) {
            throw e;
        } catch (IllegalArgumentException | SecurityException e) {
            throw new ServiceException("数据源配置不合法：" + e.getMessage());
        } catch (Exception e) {
            throw new ServiceException("数据源配置无法解析：" + e.getMessage());
        }
    }

    public List<Map<String, Object>> queryDataSource(String dataSourceId, Map<String, Object> params) {
        log.info("查询数据源: dataSourceId={}", dataSourceId);

        List<StepFormDataSource> list = dataSourceRepository.selectByDataSourceId(dataSourceId);
        if (list == null || list.isEmpty()) {
            log.warn("数据源不存在: dataSourceId={}", dataSourceId);
            return new ArrayList<>();
        }

        StepFormDataSource dataSource = list.get(0);
        return queryDataByType(dataSource, params);
    }

    private List<Map<String, Object>> queryDataByType(StepFormDataSource dataSource, Map<String, Object> params) {
        String sourceType = dataSource.getSourceType() != null ? String.valueOf(dataSource.getSourceType()) : "1";
        String sourceValue = dataSource.getSourceValue();

        return switch (sourceType) {
            case "2" -> queryApiData(sourceValue, params);
            case "3" -> queryDictData(sourceValue, params);
            case "4" -> querySqlDictData(sourceValue, params);
            default -> querySqlData(sourceValue, params);
        };
    }

    private List<Map<String, Object>> querySqlData(String sql, Map<String, Object> params) {
        try {
            // 安全加固（M-02）：执行期兜底。存量数据源可能是在本加固之前入库的，
            // 不能只靠保存时校验，因此每次执行都重新做「单条只读 SELECT」判定。
            String guardedSql = SqlSelectGuard.toReadOnlySelect(sql, MAX_QUERY_ROWS);

            // 安全加固（Semgrep SQL_INJECTION）：占位符不再替换成字面量拼进 SQL，
            // 而是改写成 ? 并以参数绑定执行，表单里的运行时取值无法改变 SQL 结构。
            List<Object> args = new ArrayList<>();
            String execSql = buildParameterizedSql(guardedSql, params, args);
            return stepFormSqlQueryGateway.queryForList(execSql, args.toArray());
        } catch (IllegalArgumentException e) {
            log.warn("拒绝执行非只读 SQL 数据源: reason={}", e.getMessage());
            return new ArrayList<>();
        } catch (Exception e) {
            log.error("SQL数据源查询失败: sql={}, error={}", sql, e.getMessage());
            return new ArrayList<>();
        }
    }

    private List<Map<String, Object>> queryApiData(String apiUrl, Map<String, Object> params) {
        log.info("API数据源查询: apiUrl={}", apiUrl);

        try {
            // 安全加固（M-02 / N-12）：目标地址由配置者决定，必须先过统一 SSRF 守卫
            SsrfGuard.assertUrlAllowed(apiUrl);

            // 关闭自动重定向：否则一次合法请求可以被 302 跳到内网地址，绕过上面的校验
            HttpResponse response = HttpRequest.get(apiUrl)
                    .form(params == null ? Map.of() : params)
                    .timeout(API_TIMEOUT_MILLIS)
                    .setFollowRedirects(false)
                    .execute();

            int status = response.getStatus();
            if (status >= 300 && status < 400) {
                log.warn("API数据源返回重定向，已拒绝跟随: apiUrl={}, status={}", apiUrl, status);
                return new ArrayList<>();
            }
            if (status < 200 || status >= 300) {
                log.warn("API数据源返回非成功状态: apiUrl={}, status={}", apiUrl, status);
                return new ArrayList<>();
            }

            String body = readLimitedBody(response);
            if (body == null) {
                return new ArrayList<>();
            }

            JsonNode arrayNode = objectMapper.readTree(body);
            List<Map<String, Object>> result = new ArrayList<>();
            if (arrayNode.isArray()) {
                for (JsonNode node : arrayNode) {
                    if (result.size() >= MAX_QUERY_ROWS) {
                        log.warn("API数据源返回行数超过上限，已截断: apiUrl={}, limit={}", apiUrl, MAX_QUERY_ROWS);
                        break;
                    }
                    result.add(objectMapper.convertValue(node, new TypeReference<Map<String, Object>>() {}));
                }
            }
            return result;
        } catch (SecurityException e) {
            log.warn("拒绝访问的 API 数据源地址: apiUrl={}, reason={}", apiUrl, e.getMessage());
            return new ArrayList<>();
        } catch (Exception e) {
            log.error("API数据源查询失败: apiUrl={}, error={}", apiUrl, e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * 读取响应体，最多 {@link #MAX_RESPONSE_BYTES} 字节。
     * 超限时不返回半截 JSON（半截 JSON 解析必然失败，只会误导排障），直接判为不可用。
     */
    private String readLimitedBody(HttpResponse response) throws java.io.IOException {
        InputStream stream = response.bodyStream();
        if (stream == null) {
            return null;
        }
        try (InputStream in = stream) {
            byte[] bytes = in.readNBytes(MAX_RESPONSE_BYTES + 1);
            if (bytes.length > MAX_RESPONSE_BYTES) {
                log.warn("API数据源响应体超过 {} 字节，已丢弃", MAX_RESPONSE_BYTES);
                return null;
            }
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }

    private List<Map<String, Object>> queryDictData(String dictType, Map<String, Object> params) {
        log.info("字典数据源查询: dictType={}", dictType);

        try {
            if (sysDictDataRepository != null) {
                // 从系统字典表查询
                List<SysDictData> dictDataList = sysDictDataRepository.selectByDictType(dictType);

                List<Map<String, Object>> result = new ArrayList<>();
                for (SysDictData dictData : dictDataList) {
                    Map<String, Object> item = new HashMap<>();
                    item.put("value", dictData.getDictValue());
                    item.put("label", dictData.getDictLabel());
                    item.put("cssClass", dictData.getCssClass());
                    item.put("listClass", dictData.getListClass());
                    item.put("dictSort", dictData.getDictSort());
                    result.add(item);
                }
                return result;
            } else {
                // 如果没有系统字典仓储，使用本地查询
                log.warn("SysDictDataRepository未注入，尝试使用JDBC查询");
                return queryLocalDictData(dictType);
            }
        } catch (Exception e) {
            log.error("字典数据源查询失败: dictType={}, error={}", dictType, e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * 本地查询字典数据（备用方案）
     */
    private List<Map<String, Object>> queryLocalDictData(String dictType) {
        return stepFormSqlQueryGateway.queryDictData(dictType);
    }

    /**
     * 获取字典项标签
     */
    public String getDictLabel(String dictType, String dictValue) {
        try {
            if (sysDictDataRepository != null) {
                List<SysDictData> dictDataList = sysDictDataRepository.selectByDictType(dictType);
                for (SysDictData dictData : dictDataList) {
                    if (dictValue != null && dictValue.equals(dictData.getDictValue())) {
                        return dictData.getDictLabel();
                    }
                }
            }
        } catch (Exception e) {
            log.warn("获取字典项标签失败: dictType={}, dictValue={}", dictType, dictValue);
        }
        return dictValue;
    }

    private List<Map<String, Object>> querySqlDictData(String config, Map<String, Object> params) {
        log.info("SQL-字典混合数据源查询: config={}", config);

        try {
            JsonNode configObj = objectMapper.readTree(config);
            String sql = configObj.get("sql").asText();
            String valueField = configObj.get("valueField").asText();
            String labelField = configObj.get("labelField").asText();

            List<Map<String, Object>> rawList = querySqlData(sql, params);

            List<Map<String, Object>> result = new ArrayList<>();
            for (Map<String, Object> row : rawList) {
                Map<String, Object> item = new HashMap<>();
                item.put("value", row.get(valueField));
                item.put("label", row.get(labelField));
                result.add(item);
            }
            return result;
        } catch (Exception e) {
            log.error("SQL-字典混合数据源查询失败: config={}, error={}", config, e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * 将 SQL 中的 ${key} 占位符改写成 ?，并把对应取值按顺序收集到 args 中供参数绑定使用。
     * 模板 SQL 本身由管理员配置，但取值可能来自表单运行时数据，直接拼字面量会形成注入点。
     * 未在 params 中出现的占位符保持原样，与改写前的处理保持一致（交由 SQL 执行阶段报错）。
     */
    private String buildParameterizedSql(String sql, Map<String, Object> params, List<Object> args) {
        if (params == null || params.isEmpty()) {
            return sql;
        }

        StringBuilder sb = new StringBuilder();
        int cursor = 0;
        while (cursor < sql.length()) {
            int start = sql.indexOf("${", cursor);
            if (start < 0) {
                sb.append(sql, cursor, sql.length());
                break;
            }
            int end = sql.indexOf('}', start + 2);
            if (end < 0) {
                sb.append(sql, cursor, sql.length());
                break;
            }
            sb.append(sql, cursor, start);
            String key = sql.substring(start + 2, end);
            if (params.containsKey(key)) {
                Object value = params.get(key);
                args.add(value != null ? value.toString() : "");
                sb.append('?');
            } else {
                sb.append(sql, start, end + 1);
            }
            cursor = end + 1;
        }
        return sb.toString();
    }
}

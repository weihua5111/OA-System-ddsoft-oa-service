package org.flowengine.workflow.application.workflow.service;

import cn.hutool.http.HttpUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.StepFormDataSourceDTO;
import org.flowengine.workflow.domain.model.form.StepFormDataSource;
import org.flowengine.workflow.domain.model.form.SysDictData;
import org.flowengine.workflow.domain.repository.StepFormDataSourceRepository;
import org.flowengine.workflow.domain.repository.SysDictDataRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class StepFormDataSourceService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(StepFormDataSourceService.class);

    private final StepFormDataSourceRepository dataSourceRepository;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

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
        log.info("SQL数据源查询: sql={}", sql);

        if (jdbcTemplate == null) {
            log.warn("JdbcTemplate 未注入");
            return new ArrayList<>();
        }

        try {
            // 安全加固（Semgrep SQL_INJECTION）：占位符不再替换成字面量拼进 SQL，
            // 而是改写成 ? 并以参数绑定执行，表单里的运行时取值无法改变 SQL 结构。
            List<Object> args = new ArrayList<>();
            String execSql = buildParameterizedSql(sql, params, args);
            return jdbcTemplate.queryForList(execSql, args.toArray());
        } catch (Exception e) {
            log.error("SQL数据源查询失败: sql={}, error={}", sql, e.getMessage());
            return new ArrayList<>();
        }
    }

    private List<Map<String, Object>> queryApiData(String apiUrl, Map<String, Object> params) {
        log.info("API数据源查询: apiUrl={}", apiUrl);

        try {
            String response = HttpUtil.get(apiUrl, params, 5000);
            JsonNode arrayNode = objectMapper.readTree(response);
            List<Map<String, Object>> result = new ArrayList<>();
            if (arrayNode.isArray()) {
                for (JsonNode node : arrayNode) {
                    result.add(objectMapper.convertValue(node, new TypeReference<Map<String, Object>>() {}));
                }
            }
            return result;
        } catch (Exception e) {
            log.error("API数据源查询失败: apiUrl={}, error={}", apiUrl, e.getMessage());
            return new ArrayList<>();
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
        if (jdbcTemplate == null) {
            return new ArrayList<>();
        }

        try {
            String sql = "SELECT dict_value AS value, dict_label AS label, css_class, list_class, dict_sort " +
                    "FROM sys_dict_data WHERE dict_type = ? AND status = '0' ORDER BY dict_sort";
            List<Map<String, Object>> result = jdbcTemplate.queryForList(sql, dictType);
            return result != null ? result : new ArrayList<>();
        } catch (Exception e) {
            log.warn("本地字典查询失败: dictType={}, error={}", dictType, e.getMessage());
            return new ArrayList<>();
        }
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

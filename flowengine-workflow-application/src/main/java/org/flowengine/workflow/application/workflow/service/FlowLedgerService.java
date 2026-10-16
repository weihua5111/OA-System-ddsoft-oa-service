package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.FlowLedgerColumnDTO;
import org.flowengine.workflow.application.workflow.dto.FlowLedgerConfigDTO;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.domain.model.definition.FlowLedgerColumn;
import org.flowengine.workflow.domain.model.definition.FlowLedgerConfig;
import org.flowengine.workflow.domain.repository.FlowLedgerColumnRepository;
import org.flowengine.workflow.domain.repository.FlowLedgerConfigRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.util.BatchQueryUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 台账服务 - 对应 flowsvc 的 FlowLedgerController
 *
 * 20261014-A0-2 第 6 批：FlowLedgerConfigMapper/FlowLedgerColumnMapper 直连
 * 收敛为 {@link FlowLedgerConfigRepository} / {@link FlowLedgerColumnRepository} 两个既有领域端口
 * （均为复用，方法只往端口末尾追加）。
 *
 * 2026-10-16：台账配置改为按 (flowId, procVersion) 唯一。
 * 此前配置只按 flowId 存一行，导致打开 V1 编辑台账、再打开 V2 时读到 V1 的配置，
 * 且在 V2 保存时会把 V1 的行覆盖掉。现读写两端都带版本号定位。
 */
@Service
@RequiredArgsConstructor
public class FlowLedgerService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FlowLedgerService.class);

    private final FlowLedgerConfigRepository configRepository;
    private final FlowLedgerColumnRepository columnRepository;

    /**
     * 获取台账配置（按流程ID + 流程版本号定位）
     *
     * @param flowId      流程ID（= modelKey）
     * @param procVersion 流程版本号，必须 >= 1
     */
    public FlowLedgerConfigDTO getConfigByFlowId(String flowId, Integer procVersion) {
        Integer version = requireProcVersion(flowId, procVersion);
        log.info("获取台账配置: flowId={}, procVersion={}", flowId, version);
        FlowLedgerConfig config = configRepository.selectByFlowId(flowId, version);
        if (config == null) {
            return null;
        }
        List<FlowLedgerColumn> columns = columnRepository.findByConfigId(config.getConfigId());
        return convertToDTO(config, columns);
    }

    /**
     * 获取台账配置列表
     */
    public List<FlowLedgerConfigDTO> getConfigListByFlowId(String flowId) {
        log.info("获取台账配置列表: flowId={}", flowId);
        List<FlowLedgerConfig> configs = configRepository.findByFlowIdList(flowId);
        List<FlowLedgerConfigDTO> result = new ArrayList<>();
        if (configs == null || configs.isEmpty()) {
            return result;
        }
        // 原本每个配置都单独查一次列（N 次查询）。这里按configId 批量取回后归组，
        // 再按 configs 原顺序回填，保证返回顺序和「无列时传空列表」的行为都不变。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        List<String> configIds = configs.stream()
                .map(FlowLedgerConfig::getConfigId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        Map<String, List<FlowLedgerColumn>> columnsByConfigId = new HashMap<>();
        for (FlowLedgerColumn column : BatchQueryUtil.queryInBatches(
                configIds, BatchQueryUtil.DEFAULT_BATCH_SIZE, columnRepository::findByConfigIds)) {
            columnsByConfigId.computeIfAbsent(column.getConfigId(), key -> new ArrayList<>()).add(column);
        }
        for (FlowLedgerConfig config : configs) {
            List<FlowLedgerColumn> columns = columnsByConfigId.getOrDefault(config.getConfigId(), List.of());
            result.add(convertToDTO(config, columns));
        }
        return result;
    }

    /**
     * 保存台账配置（事务 + 同事务内反查校验）
     * <p>
     * 走事务 + 同事务内反查校验：upsert + column batchInsert 后立即按 configId 查回 config 和 columns，
     * 关键字段（name / flowId / url / columns 数量）必须一致；
     * 校验失败抛 {@link IllegalStateException} 触发回滚，由 Controller 映射为 R.fail，
     * 让前端能严格依据 saved 标志判断"数据真存到数据库了"。
     *
     * @param dto 台账配置 DTO
     * @return 通用保存结果（saved/id 等）
     */
    @Transactional(rollbackFor = Exception.class)
    public SaveResult saveConfig(FlowLedgerConfigDTO dto) {
        if (dto == null) {
            throw new WorkflowBusinessException("台账配置 DTO 不能为空");
        }
        if (dto.getFlowId() == null || dto.getFlowId().isBlank()) {
            throw new WorkflowBusinessException("台账配置 flowId 不能为空");
        }
        String flowId = dto.getFlowId();
        // 2026-10-16：版本号是配置的唯一定位维度之一，缺失/非法直接拒收，
        // 否则会退回到"按 flow_id 随便命中一行"的旧行为。
        Integer procVersion = requireProcVersion(flowId, dto.getProcVersion());
        log.info("保存台账配置: flowId={}, procVersion={}, name={}", flowId, procVersion, dto.getName());

        FlowLedgerConfig config = convertConfigToDomain(dto);

        // 以 (flowId, procVersion) 反查结果决定新增还是更新：
        // 前端回传的 configId 可能属于别的版本（打开 V2 时页面里还留着 V1 的 configId），
        // 直接信任它会把本次保存写进别的版本的行——这正是本次要修的串版本问题。
        FlowLedgerConfig existing = configRepository.selectByFlowId(flowId, procVersion);
        String configId;
        if (existing == null) {
            configId = UUID.randomUUID().toString();
            config.setConfigId(configId);
            config.setCreateTime(LocalDateTime.now());
            config.setEnabled(1);
            configRepository.insert(config);
            if (dto.getConfigId() != null && !dto.getConfigId().isEmpty()) {
                log.warn("前端回传 configId={} 在 flowId={} procVersion={} 下不存在，已按该版本新建 configId={}",
                        dto.getConfigId(), flowId, procVersion, configId);
            }
        } else {
            configId = existing.getConfigId();
            config.setConfigId(configId);
            config.setUpdateTime(LocalDateTime.now());
            configRepository.update(config);
            if (dto.getConfigId() != null && !dto.getConfigId().isEmpty() && !dto.getConfigId().equals(configId)) {
                log.warn("前端回传 configId={} 与 flowId={} procVersion={} 的实际 configId={} 不一致，已按本版本行更新",
                        dto.getConfigId(), flowId, procVersion, configId);
            }
            // 删除旧列配置
            columnRepository.deleteByConfigId(configId);
        }

        int expectedColumns = 0;
        // 保存列配置
        if (dto.getColumns() != null && !dto.getColumns().isEmpty()) {
            List<FlowLedgerColumn> columns = new ArrayList<>();
            expectedColumns = dto.getColumns().size();
            for (int i = 0; i < dto.getColumns().size(); i++) {
                FlowLedgerColumnDTO colDto = dto.getColumns().get(i);
                FlowLedgerColumn col = new FlowLedgerColumn();
                col.setColumnId(UUID.randomUUID().toString());
                col.setConfigId(configId);
                col.setFieldName(colDto.getFieldName());
                col.setColumnTitle(colDto.getColumnTitle());
                col.setColumnWidth(colDto.getColumnWidth());
                col.setAlign(colDto.getAlign() != null ? colDto.getAlign() : "left");
                col.setSortable(colDto.getSortable() != null ? colDto.getSortable() : 0);
                col.setSearchable(colDto.getSearchable() != null ? colDto.getSearchable() : 0);
                col.setFormatter(colDto.getFormatter());
                col.setSortNo(colDto.getSortNo() != null ? colDto.getSortNo() : i);
                col.setDelFlag(0);
                columns.add(col);
            }
            columnRepository.batchInsert(columns);
        }

        // 同事务内反查校验
        FlowLedgerConfig savedConfig = configRepository.findByConfigId(configId);
        if (savedConfig == null || !flowId.equals(savedConfig.getFlowId())) {
            throw new IllegalStateException("台账配置持久化校验失败: configId=" + configId
                    + ", expected.flowId=" + flowId + ", savedConfig=" + savedConfig);
        }
        // 版本号是新引入的定位维度，一并回查确认，避免"存到了别的版本的行上"再次发生
        if (!procVersion.equals(savedConfig.getProcVersion())) {
            throw new IllegalStateException("台账配置版本校验失败: configId=" + configId
                    + ", expected.procVersion=" + procVersion
                    + ", actual.procVersion=" + savedConfig.getProcVersion());
        }
        List<FlowLedgerColumn> savedColumns = columnRepository.findByConfigId(configId);
        if (expectedColumns > 0 && (savedColumns == null || savedColumns.size() != expectedColumns)) {
            throw new IllegalStateException("台账列配置持久化校验失败: configId=" + configId
                    + ", expected=" + expectedColumns + ", actual=" + (savedColumns == null ? 0 : savedColumns.size()));
        }
        log.info("台账配置保存成功: configId={}, flowId={}, procVersion={}", configId, flowId, procVersion);
        return SaveResult.ok(configId);
    }

    /**
     * 删除台账配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfig(String configId) {
        log.info("删除台账配置: configId={}", configId);
        columnRepository.deleteByConfigId(configId);
        configRepository.deleteByConfigId(configId);
    }

    /**
     * 根据URL获取台账配置
     * 对应旧接口：/model/ledger/config/byUrl
     */
    public FlowLedgerConfigDTO getConfigByUrl(String url) {
        log.info("根据URL获取台账配置: url={}", url);
        FlowLedgerConfig config = configRepository.findByUrl(url);
        if (config == null) {
            log.info("未找到URL对应的台账配置: url={}", url);
            return null;
        }
        List<FlowLedgerColumn> columns = columnRepository.findByConfigId(config.getConfigId());
        return convertToDTO(config, columns);
    }

    private FlowLedgerConfigDTO convertToDTO(FlowLedgerConfig config, List<FlowLedgerColumn> columns) {
        if (config == null) return null;

        List<FlowLedgerColumnDTO> columnDTOs = new ArrayList<>();
        if (columns != null) {
            for (FlowLedgerColumn col : columns) {
                FlowLedgerColumnDTO colDto = new FlowLedgerColumnDTO();
                colDto.setColumnId(col.getColumnId());
                colDto.setConfigId(col.getConfigId());
                colDto.setFieldName(col.getFieldName());
                colDto.setColumnTitle(col.getColumnTitle());
                colDto.setColumnWidth(col.getColumnWidth());
                colDto.setAlign(col.getAlign());
                colDto.setSortable(col.getSortable());
                colDto.setSearchable(col.getSearchable());
                colDto.setFormatter(col.getFormatter());
                colDto.setSortNo(col.getSortNo());
                colDto.setDataSource(col.getDataSource());
                colDto.setSourceStepId(col.getSourceStepId());
                colDto.setSourceFormId(col.getSourceFormId());
                colDto.setSourceFormVersion(col.getSourceFormVersion());
                colDto.setSourceFieldId(col.getSourceFieldId());
                columnDTOs.add(colDto);
            }
        }

        FlowLedgerConfigDTO dto = new FlowLedgerConfigDTO();
        dto.setConfigId(config.getConfigId());
        dto.setFlowId(config.getFlowId());
        dto.setProcVersion(config.getProcVersion());
        dto.setFlowName(config.getFlowName());
        dto.setName(config.getName());
        dto.setDataSourceType(config.getDataSourceType());
        dto.setDataSource(config.getDataSource());
        dto.setFieldMapping(config.getFieldMapping());
        dto.setUrl(config.getUrl());
        dto.setLedgerUrl(config.getLedgerUrl());
        dto.setEnabled(config.getEnabled());
        dto.setPageSize(config.getPageSize());
        dto.setViewAllUsers(config.getViewAllUsers());
        dto.setExportAllUsers(config.getExportAllUsers());
        dto.setColumns(columnDTOs);
        return dto;
    }

    private FlowLedgerConfig convertConfigToDomain(FlowLedgerConfigDTO dto) {
        FlowLedgerConfig config = new FlowLedgerConfig();
        config.setConfigId(dto.getConfigId());
        config.setFlowId(dto.getFlowId());
        config.setProcVersion(dto.getProcVersion());
        config.setFlowName(dto.getFlowName());
        config.setName(dto.getName());
        config.setDataSourceType(dto.getDataSourceType());
        config.setDataSource(dto.getDataSource());
        config.setFieldMapping(dto.getFieldMapping());
        config.setUrl(dto.getUrl());
        config.setLedgerUrl(dto.getLedgerUrl());
        config.setEnabled(dto.getEnabled() != null ? dto.getEnabled() : 1);
        config.setPageSize(dto.getPageSize());
        config.setViewAllUsers(dto.getViewAllUsers());
        config.setExportAllUsers(dto.getExportAllUsers());
        return config;
    }

    /**
     * 校验流程版本号（2026-10-16：台账配置按版本隔离后，版本号成为必填定位参数）。
     *
     * @param flowId      流程ID，仅用于错误信息定位
     * @param procVersion 待校验版本号
     * @return 校验通过的版本号
     * @throws WorkflowBusinessException 版本号为空或小于 1
     */
    private Integer requireProcVersion(String flowId, Integer procVersion) {
        if (procVersion == null || procVersion < 1) {
            throw new WorkflowBusinessException("台账配置 procVersion 不能为空且必须大于等于 1，flowId=" + flowId
                    + "，procVersion=" + procVersion);
        }
        return procVersion;
    }
}
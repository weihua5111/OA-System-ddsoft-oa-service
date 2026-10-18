package org.flowengine.application.report.service;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.model.report.entity.ReportDatasource;
import org.flowengine.domain.repository.report.ReportDatasourceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.report.dto.ReportDatasourceRequestDTO;
import org.flowengine.application.report.dto.ReportDatasourceResponseDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表数据源应用服务
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportDatasourceApplicationService {

    private final ReportDatasourceRepository reportDatasourceRepository;

    /**
     * 创建数据源
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportDatasourceResponseDTO createDatasource(ReportDatasourceRequestDTO request, Long createBy) {
        log.info("创建数据源: name={}, type={}", request.getDatasourceName(), request.getDatasourceType());

        ReportDatasource datasource = toEntity(request);
        datasource.setCreateBy(createBy);
        datasource.setCreateTime(LocalDateTime.now());
        datasource.setDelFlag(false);
        datasource.setEnabled(true);
        datasource.setTestResult("NOT_TESTED");
        datasource.setReportCount(0);

        ReportDatasource created = reportDatasourceRepository.save(datasource);
        return toResponseDTO(created);
    }

    /**
     * 更新数据源
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportDatasourceResponseDTO updateDatasource(ReportDatasourceRequestDTO request, Long updateBy) {
        log.info("更新数据源: id={}, name={}", request.getDatasourceId(), request.getDatasourceName());

        ReportDatasource datasource = reportDatasourceRepository.findById(request.getDatasourceId())
                .orElseThrow(() -> new IllegalArgumentException("数据源不存在"));

        // R2-F-11：仅创建人或管理员可修改数据源
        assertManageable(datasource, updateBy);

        datasource.setDatasourceName(request.getDatasourceName());
        datasource.setDatasourceCode(request.getDatasourceCode());
        datasource.setDatasourceType(request.getDatasourceType());
        datasource.setConnectionConfig(request.getConnectionConfig());
        datasource.setPoolConfig(request.getPoolConfig());
        datasource.setEnabled(request.getEnabled());
        datasource.setDescription(request.getDescription());
        datasource.setUpdateBy(updateBy);
        datasource.setUpdateTime(LocalDateTime.now());
        datasource.setTestResult("NOT_TESTED");

        ReportDatasource updated = reportDatasourceRepository.update(datasource);
        return toResponseDTO(updated);
    }

    /**
     * 根据ID查询数据源
     */
    public ReportDatasourceResponseDTO getById(Long datasourceId, Long currentUserId) {
        ReportDatasource datasource = reportDatasourceRepository.findById(datasourceId)
                .orElseThrow(() -> new IllegalArgumentException("数据源不存在"));
        // R2-F-11：连接配置详情仅创建人或管理员可查看
        assertManageable(datasource, currentUserId);
        return toResponseDTO(datasource);
    }

    /**
     * 查询所有启用的数据源
     */
    public List<ReportDatasourceResponseDTO> getAllEnabled() {
        List<ReportDatasource> datasources = reportDatasourceRepository.findAllEnabled();
        return datasources.stream().map(this::toResponseDTO).collect(Collectors.toList());
    }

    /**
     * 查询所有数据源
     */
    public List<ReportDatasourceResponseDTO> getAll() {
        List<ReportDatasource> datasources = reportDatasourceRepository.findAll();
        return datasources.stream().map(this::toResponseDTO).collect(Collectors.toList());
    }

    /**
     * 分页查询数据源
     */
    public List<ReportDatasourceResponseDTO> queryByPage(int page, int pageSize, String keyword) {
        List<ReportDatasource> datasources = reportDatasourceRepository.findByPage(page, pageSize, keyword);
        return datasources.stream().map(this::toResponseDTO).collect(Collectors.toList());
    }

    /**
     * 根据类型查询数据源
     */
    public List<ReportDatasourceResponseDTO> getByType(String datasourceType) {
        List<ReportDatasource> datasources = reportDatasourceRepository.findByType(datasourceType);
        return datasources.stream().map(this::toResponseDTO).collect(Collectors.toList());
    }

    /**
     * 删除数据源
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteDatasource(Long datasourceId, Long currentUserId) {
        log.info("删除数据源: id={}", datasourceId);

        ReportDatasource datasource = reportDatasourceRepository.findById(datasourceId)
                .orElseThrow(() -> new IllegalArgumentException("数据源不存在"));

        // R2-F-11：仅创建人或管理员可删除数据源
        assertManageable(datasource, currentUserId);

        // 检查是否被报表使用
        if (reportDatasourceRepository.isUsedByReports(datasourceId)) {
            throw new IllegalStateException("该数据源正在被报表使用，无法删除");
        }

        return reportDatasourceRepository.deleteById(datasourceId);
    }

    /**
     * 测试数据源连接
     */
    @Transactional(rollbackFor = Exception.class)
    public ReportDatasourceResponseDTO testConnection(Long datasourceId, Long currentUserId) {
        log.info("测试数据源连接: id={}", datasourceId);

        ReportDatasource datasource = reportDatasourceRepository.findById(datasourceId)
                .orElseThrow(() -> new IllegalArgumentException("数据源不存在"));

        // R2-F-11：仅创建人或管理员可测试连接
        assertManageable(datasource, currentUserId);

        boolean success = reportDatasourceRepository.testConnection(datasourceId);
        datasource.setTestResult(success ? "SUCCESS" : "FAILED");
        datasource.setLastTestTime(LocalDateTime.now());

        ReportDatasource updated = reportDatasourceRepository.update(datasource);
        return toResponseDTO(updated);
    }

    /**
     * 检查数据源名称是否存在
     */
    public boolean existsByName(String datasourceName, Long excludeId) {
        return reportDatasourceRepository.existsByName(datasourceName, excludeId);
    }

    /**
     * R2-F-11：数据源归属校验——创建人本人或管理员放行，否则拒绝（无已注册数据源权限点，按规范用登录态比对 + isAdmin）
     */
    private void assertManageable(ReportDatasource datasource, Long currentUserId) {
        if (LoginHelper.isAdmin()) {
            return;
        }
        if (currentUserId != null && currentUserId.equals(datasource.getCreateBy())) {
            return;
        }
        throw new IllegalArgumentException("无权操作该数据源");
    }

    /**
     * DTO 转实体
     */
    private ReportDatasource toEntity(ReportDatasourceRequestDTO dto) {
        return ReportDatasource.builder()
                .datasourceName(dto.getDatasourceName())
                .datasourceCode(dto.getDatasourceCode())
                .datasourceType(dto.getDatasourceType())
                .connectionConfig(dto.getConnectionConfig())
                .poolConfig(dto.getPoolConfig())
                .enabled(dto.getEnabled() != null ? dto.getEnabled() : true)
                .description(dto.getDescription())
                .build();
    }

    /**
     * 实体转DTO
     */
    private ReportDatasourceResponseDTO toResponseDTO(ReportDatasource entity) {
        ReportDatasourceResponseDTO dto = new ReportDatasourceResponseDTO();
        dto.setDatasourceId(entity.getDatasourceId());
        dto.setDatasourceName(entity.getDatasourceName());
        dto.setDatasourceCode(entity.getDatasourceCode());
        dto.setDatasourceType(entity.getDatasourceType());
        dto.setEnabled(entity.getEnabled());
        dto.setTestResult(entity.getTestResult());
        dto.setLastTestTime(entity.getLastTestTime());
        dto.setDescription(entity.getDescription());
        dto.setReportCount(entity.getReportCount());
        dto.setCreateTime(entity.getCreateTime());
        dto.setUpdateTime(entity.getUpdateTime());

        // 设置类型描述
        if (entity.getDatasourceType() != null) {
            dto.setDatasourceTypeDesc(getDatasourceTypeDesc(entity.getDatasourceType()));
        }

        // 脱敏连接配置
        if (entity.getConnectionConfig() != null) {
            dto.setConnectionConfigMasked(maskConnectionConfig(entity.getConnectionConfig()));
        }

        return dto;
    }

    private String getDatasourceTypeDesc(String type) {
        return switch (type) {
            case "MYSQL" -> "MySQL";
            case "POSTGRESQL" -> "PostgreSQL";
            case "ORACLE" -> "Oracle";
            case "SQLSERVER" -> "SQL Server";
            case "MONGODB" -> "MongoDB";
            case "API" -> "API接口";
            case "FILE" -> "文件数据";
            default -> type;
        };
    }

    private String maskConnectionConfig(String config) {
        // 简单脱敏：隐藏密码
        if (config.contains("password") || config.contains("pwd")) {
            return config.replaceAll("(\"password\"\\s*:\\s*)\"[^\"]*\"", "$1\"******\"")
                        .replaceAll("(\"pwd\"\\s*:\\s*)\"[^\"]*\"", "$1\"******\"");
        }
        return config;
    }
}
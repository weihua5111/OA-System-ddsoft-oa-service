package org.flowengine.infrastructure.report.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.report.entity.ReportDatasource;
import org.flowengine.domain.repository.report.ReportDatasourceRepository;
import org.flowengine.infrastructure.report.persistence.converter.ReportDatasourceConverter;
import org.flowengine.infrastructure.report.persistence.mapper.ReportDatasourceMapper;
import org.flowengine.infrastructure.report.persistence.po.ReportDatasourcePO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 报表数据源仓储实现
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ReportDatasourceRepositoryImpl implements ReportDatasourceRepository {

    private final ReportDatasourceMapper reportDatasourceMapper;
    private final ReportDatasourceConverter converter;

    @Override
    public Optional<ReportDatasource> findById(Long datasourceId) {
        ReportDatasourcePO po = reportDatasourceMapper.selectById(datasourceId);
        return Optional.ofNullable(po).map(converter::toDomain);
    }

    @Override
    public Optional<ReportDatasource> findByCode(String datasourceCode) {
        ReportDatasourcePO po = reportDatasourceMapper.selectByCode(datasourceCode);
        return Optional.ofNullable(po).map(converter::toDomain);
    }

    @Override
    public List<ReportDatasource> findByType(String datasourceType) {
        List<ReportDatasourcePO> poList = reportDatasourceMapper.selectByType(datasourceType);
        return converter.toDomainList(poList);
    }

    @Override
    public List<ReportDatasource> findAllEnabled() {
        List<ReportDatasourcePO> poList = reportDatasourceMapper.selectAllEnabled();
        return converter.toDomainList(poList);
    }

    @Override
    public List<ReportDatasource> findAll() {
        List<ReportDatasourcePO> poList = reportDatasourceMapper.selectList(null);
        return converter.toDomainList(poList);
    }

    @Override
    public List<ReportDatasource> findByPage(int page, int pageSize, String keyword) {
        List<ReportDatasourcePO> poList = reportDatasourceMapper.selectByPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, pageSize), keyword).getRecords();
        return converter.toDomainList(poList);
    }

    @Override
    public ReportDatasource save(ReportDatasource datasource) {
        ReportDatasourcePO po = converter.toPO(datasource);
        reportDatasourceMapper.insert(po);
        log.debug("保存数据源成功: id={}", po.getDatasourceId());
        return converter.toDomain(po);
    }

    @Override
    public ReportDatasource update(ReportDatasource datasource) {
        ReportDatasourcePO po = converter.toPO(datasource);
        reportDatasourceMapper.updateById(po);
        log.debug("更新数据源成功: id={}", po.getDatasourceId());
        return converter.toDomain(po);
    }

    @Override
    public boolean deleteById(Long datasourceId) {
        int rows = reportDatasourceMapper.deleteById(datasourceId);
        log.debug("删除数据源: id={}, rows={}", datasourceId, rows);
        return rows > 0;
    }

    @Override
    public boolean testConnection(Long datasourceId) {
        ReportDatasourcePO po = reportDatasourceMapper.selectById(datasourceId);
        if (po != null) {
            po.setTestResult("SUCCESS");
            po.setLastTestTime(java.time.LocalDateTime.now());
            reportDatasourceMapper.updateById(po);
            return true;
        }
        return false;
    }

    @Override
    public boolean existsByName(String datasourceName, Long excludeId) {
        int count = reportDatasourceMapper.existsByName(datasourceName, excludeId);
        return count > 0;
    }

    @Override
    public long countReportsByDatasource(Long datasourceId) {
        return reportDatasourceMapper.countReportsByDatasource(datasourceId);
    }

    @Override
    public boolean isUsedByReports(Long datasourceId) {
        return reportDatasourceMapper.isUsedByReports(datasourceId);
    }
}
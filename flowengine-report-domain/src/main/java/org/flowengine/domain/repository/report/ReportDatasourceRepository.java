package org.flowengine.domain.repository.report;

import org.flowengine.domain.model.report.entity.ReportDatasource;
import java.util.List;
import java.util.Optional;

/**
 * 报表数据源仓储接口
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
public interface ReportDatasourceRepository {

    /**
     * 根据ID查询数据源
     *
     * @param datasourceId 数据源ID
     * @return 数据源实体
     */
    Optional<ReportDatasource> findById(Long datasourceId);

    /**
     * 根据数据源编码查询
     *
     * @param datasourceCode 数据源编码
     * @return 数据源实体
     */
    Optional<ReportDatasource> findByCode(String datasourceCode);

    /**
     * 根据数据源类型查询
     *
     * @param datasourceType 数据源类型
     * @return 数据源列表
     */
    List<ReportDatasource> findByType(String datasourceType);

    /**
     * 查询所有启用的数据源
     *
     * @return 数据源列表
     */
    List<ReportDatasource> findAllEnabled();

    /**
     * 查询所有数据源
     *
     * @return 数据源列表
     */
    List<ReportDatasource> findAll();

    /**
     * 分页查询数据源
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @param keyword 关键词
     * @return 数据源列表
     */
    List<ReportDatasource> findByPage(int page, int pageSize, String keyword);

    /**
     * 保存数据源
     *
     * @param datasource 数据源实体
     * @return 保存后的数据源实体
     */
    ReportDatasource save(ReportDatasource datasource);

    /**
     * 更新数据源
     *
     * @param datasource 数据源实体
     * @return 更新后的数据源实体
     */
    ReportDatasource update(ReportDatasource datasource);

    /**
     * 删除数据源
     *
     * @param datasourceId 数据源ID
     * @return 是否删除成功
     */
    boolean deleteById(Long datasourceId);

    /**
     * 测试数据源连接
     *
     * @param datasourceId 数据源ID
     * @return 是否连接成功
     */
    boolean testConnection(Long datasourceId);

    /**
     * 检查数据源名称是否存在
     *
     * @param datasourceName 数据源名称
     * @param excludeId 排除的数据源ID
     * @return 是否存在
     */
    boolean existsByName(String datasourceName, Long excludeId);

    /**
     * 统计使用该数据源的报表数量
     *
     * @param datasourceId 数据源ID
     * @return 报表数量
     */
    long countReportsByDatasource(Long datasourceId);

    /**
     * 检查数据源是否被报表使用
     *
     * @param datasourceId 数据源ID
     * @return 是否被使用
     */
    boolean isUsedByReports(Long datasourceId);
}
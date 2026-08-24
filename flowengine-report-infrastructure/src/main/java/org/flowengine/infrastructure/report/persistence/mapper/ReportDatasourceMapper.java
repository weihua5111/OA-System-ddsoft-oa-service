package org.flowengine.infrastructure.report.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.infrastructure.report.persistence.po.ReportDatasourcePO;

import java.util.List;

/**
 * 报表数据源 Mapper 接口
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Mapper
public interface ReportDatasourceMapper extends BaseMapper<ReportDatasourcePO> {

    /**
     * 根据数据源编码查询
     */
    @Select("SELECT * FROM fe_report_datasource WHERE datasource_code = #{datasourceCode} AND del_flag = false")
    ReportDatasourcePO selectByCode(@Param("datasourceCode") String datasourceCode);

    /**
     * 根据数据源类型查询
     */
    @Select("SELECT * FROM fe_report_datasource WHERE datasource_type = #{datasourceType} AND del_flag = false")
    List<ReportDatasourcePO> selectByType(@Param("datasourceType") String datasourceType);

    /**
     * 查询所有启用的数据源
     */
    @Select("SELECT * FROM fe_report_datasource WHERE enabled = true AND del_flag = false ORDER BY create_time DESC")
    List<ReportDatasourcePO> selectAllEnabled();

    /**
     * 检查数据源名称是否存在
     */
    @Select("SELECT COUNT(1) FROM fe_report_datasource WHERE datasource_name = #{datasourceName} AND del_flag = false AND datasource_id != #{excludeId}")
    int existsByName(@Param("datasourceName") String datasourceName, @Param("excludeId") Long excludeId);

    /**
     * 统计使用该数据源的报表数量
     */
    @Select("SELECT COUNT(1) FROM fe_report_design WHERE datasource_id = #{datasourceId} AND del_flag = false")
    long countReportsByDatasource(@Param("datasourceId") Long datasourceId);

    /**
     * 检查数据源是否被报表使用
     */
    @Select("SELECT COUNT(1) FROM fe_report_design WHERE datasource_id = #{datasourceId} AND del_flag = false")
    boolean isUsedByReports(@Param("datasourceId") Long datasourceId);

    /**
     * 分页查询数据源
     */
    Page<ReportDatasourcePO> selectByPage(Page<ReportDatasourcePO> page, @Param("keyword") String keyword);
}
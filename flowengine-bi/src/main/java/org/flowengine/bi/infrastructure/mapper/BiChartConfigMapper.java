package org.flowengine.bi.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.bi.domain.entity.BiChartConfig;

import java.util.List;

/**
 * BI图表配置Mapper接口
 * <p>
 * ⚠️ 约束：所有方法必须显式指定列名，禁止 SELECT *
 * <p>
 * 列白名单说明（bi_chart_config表）：
 * <ul>
 *   <li>查询可用列：id, report_id, chart_name, chart_type, data_query,
 *       x_axis_field, y_axis_field, series_field, legend_field,
 *       color_scheme, config_json, width, height, position,
 *       create_by, create_time, update_by, update_time, del_flag, remark</li>
 *   <li>BI 层仅使用：id, report_id, chart_name, chart_type,
 *       x_axis_field, y_axis_field, series_field, legend_field,
 *       color_scheme, width, height, position, create_by, create_time,
 *       update_by, update_time, del_flag</li>
 *   <li>BI 层不使用：data_query（管理员配置SQL，BI不直接执行）、
 *       config_json（ECharts完整配置过大）、remark（备注无统计价值）</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface BiChartConfigMapper extends BaseMapper<BiChartConfig> {

    /**
     * BI 图表配置列表查询（显式列白名单）
     * ⚠️ 必须显式指定列名，禁止 SELECT *
     * <p>
     * 显式返回列（17列）：
     * id, report_id, chart_name, chart_type, x_axis_field, y_axis_field,
     * series_field, legend_field, color_scheme, width, height, position,
     * create_by, create_time, update_by, update_time, del_flag
     * <p>
     * 已排除列：data_query（管理员自定义）、config_json（ECharts配置过大）、remark（无统计价值）
     *
     * @return 图表配置列表
     */
    @Select("""
        SELECT
            id,
            report_id,
            chart_name,
            chart_type,
            x_axis_field,
            y_axis_field,
            series_field,
            legend_field,
            color_scheme,
            width,
            height,
            position,
            create_by,
            create_time,
            update_by,
            update_time,
            del_flag
        FROM bi_chart_config
        WHERE del_flag = '0'
        ORDER BY position ASC, id ASC
        """)
    List<BiChartConfig> selectBiChartConfigList();

    /**
     * BI 图表配置列表查询（按报表ID过滤）
     * ⚠️ 必须显式指定列名，禁止 SELECT *
     *
     * @param reportId 报表ID
     * @return 图表配置列表
     */
    @Select("""
        SELECT
            id,
            report_id,
            chart_name,
            chart_type,
            x_axis_field,
            y_axis_field,
            series_field,
            legend_field,
            color_scheme,
            width,
            height,
            position,
            create_by,
            create_time,
            update_by,
            update_time,
            del_flag
        FROM bi_chart_config
        WHERE del_flag = '0' AND report_id = #{reportId}
        ORDER BY position ASC, id ASC
        """)
    List<BiChartConfig> selectBiChartConfigListByReportId(@Param("reportId") Long reportId);

    /**
     * BI 图表配置分页查询（显式列白名单）
     * ⚠️ 必须显式指定列名，禁止 SELECT *
     * <p>
     * 显式返回列（17列）：与 selectBiChartConfigList 相同
     *
     * @param page 分页参数
     * @return 分页图表配置列表
     */
    @Select("""
        SELECT
            id,
            report_id,
            chart_name,
            chart_type,
            x_axis_field,
            y_axis_field,
            series_field,
            legend_field,
            color_scheme,
            width,
            height,
            position,
            create_by,
            create_time,
            update_by,
            update_time,
            del_flag
        FROM bi_chart_config
        WHERE del_flag = '0'
        ORDER BY position ASC, id ASC
        """)
    IPage<BiChartConfig> selectBiChartConfigPage(Page<BiChartConfig> page);
}

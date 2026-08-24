package org.flowengine.bi.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.bi.domain.entity.BiReport;

import java.util.List;

/**
 * BI报表配置Mapper接口
 * <p>
 * ⚠️ 约束：所有方法必须显式指定列名，禁止 SELECT *
 * <p>
 * 列白名单说明（bi_report表）：
 * <ul>
 *   <li>查询可用列：id, report_name, report_code, report_type, data_source,
 *       sql_content, config_json, refresh_interval, cache_enabled,
 *       cache_expire, status, sort, create_by, create_time,
 *       update_by, update_time, del_flag, remark</li>
 *   <li>BI 层仅使用：id, report_name, report_code, report_type,
 *       data_source, refresh_interval, cache_enabled, cache_expire,
 *       status, sort, create_by, create_time, update_by, update_time, del_flag</li>
 *   <li>BI 层不使用：sql_content（管理员自定义SQL，禁止BI直接执行）、
 *       config_json（ECharts完整配置过大）、remark（备注无统计价值）</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface BiReportMapper extends BaseMapper<BiReport> {

    /**
     * BI 报表配置列表查询（显式列白名单）
     * ⚠️ 必须显式指定列名，禁止 SELECT *
     * <p>
     * 显式返回列（15列）：
     * id, report_name, report_code, report_type, data_source,
     * refresh_interval, cache_enabled, cache_expire,
     * status, sort, create_by, create_time, update_by, update_time, del_flag
     * <p>
     * 已排除列：sql_content（管理员自定义SQL，禁止BI直接执行）、
     * config_json（ECharts配置过大）、remark（无统计价值）
     *
     * @return 报表配置列表
     */
    @Select("""
        SELECT
            id,
            report_name,
            report_code,
            report_type,
            data_source,
            refresh_interval,
            cache_enabled,
            cache_expire,
            status,
            sort,
            create_by,
            create_time,
            update_by,
            update_time,
            del_flag
        FROM bi_report
        WHERE del_flag = '0'
        ORDER BY sort ASC, id ASC
        """)
    List<BiReport> selectBiReportList();

    /**
     * BI 报表配置分页查询（显式列白名单）
     * ⚠️ 必须显式指定列名，禁止 SELECT *
     * <p>
     * 显式返回列（15列）：与 selectBiReportList 相同
     *
     * @param page 分页参数
     * @return 分页报表配置列表
     */
    @Select("""
        SELECT
            id,
            report_name,
            report_code,
            report_type,
            data_source,
            refresh_interval,
            cache_enabled,
            cache_expire,
            status,
            sort,
            create_by,
            create_time,
            update_by,
            update_time,
            del_flag
        FROM bi_report
        WHERE del_flag = '0'
        ORDER BY sort ASC, id ASC
        """)
    IPage<BiReport> selectBiReportPage(Page<BiReport> page);

    /**
     * BI 报表配置列表查询（按报表类型过滤）
     * ⚠️ 必须显式指定列名，禁止 SELECT *
     *
     * @param reportType 报表类型：1-数据报表 2-图表报表 3-混合报表
     * @return 报表配置列表
     */
    @Select("""
        SELECT
            id,
            report_name,
            report_code,
            report_type,
            data_source,
            refresh_interval,
            cache_enabled,
            cache_expire,
            status,
            sort,
            create_by,
            create_time,
            update_by,
            update_time,
            del_flag
        FROM bi_report
        WHERE del_flag = '0' AND report_type = #{reportType}
        ORDER BY sort ASC, id ASC
        """)
    List<BiReport> selectBiReportListByType(@Param("reportType") Integer reportType);
}

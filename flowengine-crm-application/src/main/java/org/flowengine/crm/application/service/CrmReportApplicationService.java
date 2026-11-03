package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.crm.api.vo.CrmReportChartVO;
import org.flowengine.crm.api.vo.CrmReportColumnVO;
import org.flowengine.crm.api.vo.CrmReportSummaryVO;
import org.flowengine.crm.api.vo.CrmReportVO;
import org.flowengine.crm.domain.query.CrmReportQuery;
import org.flowengine.crm.domain.report.CrmReportChart;
import org.flowengine.crm.domain.report.CrmReportColumn;
import org.flowengine.crm.domain.report.CrmReportData;
import org.flowengine.crm.domain.report.CrmReportSummary;
import org.flowengine.crm.domain.repository.CrmReportRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 通用报表应用服务。
 *
 * <p>20261030-chenweihua：报表域 39 张报表页全部走这一个端点，
 * 接口层不区分是哪张报表 —— 差别在报表 key 里。
 *
 * <p><b>只注入 Repository 端口</b>（规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>没有事务</b>：报表全是只读聚合，包一层事务只会把读查询的连接占用时间拉长。
 */
@Slf4j
/**
 * 20261030-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmReportApplicationService")
@RequiredArgsConstructor
public class CrmReportApplicationService {

    private final CrmReportRepository reportRepository;

    /**
     * 取一张报表。
     *
     * @param query 报表 key 与筛选条件
     * @return 报表结果
     */
    public CrmReportVO report(CrmReportQuery query) {
        CrmReportData data = reportRepository.selectReport(query);
        CrmReportVO vo = new CrmReportVO();
        vo.setReport(query.getReport());
        vo.setColumns(convertColumns(data.getColumns()));
        vo.setRows(data.getRows());
        vo.setTotal(data.getTotal());
        vo.setSummary(convertSummaries(data.getSummary()));
        vo.setChart(convertCharts(data.getChart()));
        return vo;
    }

    /** 列定义转换 */
    private List<CrmReportColumnVO> convertColumns(List<CrmReportColumn> columns) {
        List<CrmReportColumnVO> result = new ArrayList<>(columns.size());
        for (CrmReportColumn column : columns) {
            CrmReportColumnVO vo = new CrmReportColumnVO();
            vo.setKey(column.getKey());
            vo.setTitle(column.getTitle());
            vo.setNumeric(column.isNumeric());
            result.add(vo);
        }
        return result;
    }

    /** 统计条转换 */
    private List<CrmReportSummaryVO> convertSummaries(List<CrmReportSummary> summaries) {
        List<CrmReportSummaryVO> result = new ArrayList<>(summaries.size());
        for (CrmReportSummary summary : summaries) {
            result.add(new CrmReportSummaryVO(summary.getLabel(), toDecimal(summary.getValue()),
                    summary.getUnit()));
        }
        return result;
    }

    /** 图表系列转换 */
    private List<CrmReportChartVO> convertCharts(List<CrmReportChart> charts) {
        List<CrmReportChartVO> result = new ArrayList<>(charts.size());
        for (CrmReportChart chart : charts) {
            result.add(new CrmReportChartVO(chart.getName(), chart.getLabels(), chart.getValues()));
        }
        return result;
    }

    /** 统计条取值转 BigDecimal（非数值按 0 处理） */
    private java.math.BigDecimal toDecimal(Object value) {
        if (value instanceof java.math.BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new java.math.BigDecimal(number.toString());
        }
        return java.math.BigDecimal.ZERO;
    }
}

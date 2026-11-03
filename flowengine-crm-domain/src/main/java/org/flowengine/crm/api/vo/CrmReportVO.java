package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 通用报表出参。
 *
 * <p>20261030-chenweihua：结构 = { report, columns, rows, total, summary, chart }，
 * 与前端 {@code CrmReportVO} 类型一一对应。
 *
 * <p><b>rows 的取值是 JSON number</b>：项目全局 Jackson 配置把所有 Number 序列化成字符串
 * （存量模块的历史口径），CRM 契约要求金额 / 计数是 JSON number ——
 * 前端表格要按金额排序，字符串排序会把 900 排到 1000 前面，
 * 统计聚合的求和也会变成字符串拼接。这里用属性级序列化器把它摘出来。
 */
@Data
@Schema(description = "通用报表结果")
public class CrmReportVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 报表 key（与请求一致，前端可据此断言没拿到别的报表） */
    @Schema(description = "报表 key")
    private String report;

    /** 列定义 */
    @Schema(description = "列定义")
    private List<CrmReportColumnVO> columns = new ArrayList<>();

    /** 行数据（key 与列定义的 key 一一对应） */
    @Schema(description = "行数据")
    @JsonSerialize(contentUsing = org.flowengine.crm.domain.support.CrmNumberMapSerializer.class)
    private List<Map<String, Object>> rows = new ArrayList<>();

    /** 总条数（分页用） */
    @Schema(description = "总条数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Long total;

    /** 顶部统计条 */
    @Schema(description = "顶部统计条")
    private List<CrmReportSummaryVO> summary = new ArrayList<>();

    /** 图表系列 */
    @Schema(description = "图表系列")
    private List<CrmReportChartVO> chart = new ArrayList<>();
}

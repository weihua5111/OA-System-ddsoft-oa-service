package org.flowengine.crm.domain.report;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 通用报表的取数结果。
 *
 * <p>20261030-chenweihua：rows 用动态键（{@code Map<String, Object>}）而不是固定 interface ——
 * 39 张报表的列各不相同，为每张报表写一个 interface 既写不完也没法复用。
 * 列的 key 集合由 {@link CrmReportColumn} 声明，取数方保证每行都带上这些 key。
 */
@Data
public class CrmReportData {

    /** 列定义 */
    private List<CrmReportColumn> columns = new ArrayList<>();

    /** 行数据 */
    private List<Map<String, Object>> rows = new ArrayList<>();

    /** 总条数（分页用） */
    private long total;

    /** 顶部统计条 */
    private List<CrmReportSummary> summary = new ArrayList<>();

    /** 图表系列 */
    private List<CrmReportChart> chart = new ArrayList<>();
}

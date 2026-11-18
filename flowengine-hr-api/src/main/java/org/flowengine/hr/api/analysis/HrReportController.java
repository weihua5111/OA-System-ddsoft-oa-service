package org.flowengine.hr.api.analysis;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.hr.application.analysis.service.ReportService;
import org.flowengine.hr.application.analysis.vo.ReportExportVo;
import org.flowengine.hr.application.analysis.vo.ReportVo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 报表中心接口（B4-T1，六标准报表）。
 * 20261117-chenweihua：映射依据——码值真源前端 perms.ts（ANALYSIS_VIEW='hr:analysis:view'）；
 * key 白名单 6 值（roster/transfer/attendance/payroll/recruit/training）服务层校验，
 * 非法 key 统一业务异常外壳；String 参数（key/month/cols）服务层收敛。
 * 导出挂同一查看码 + changeLog 留痕（report.vue onExport R31 独立复核口径——
 * 导出入口不另立码，前端导出按钮即 ANALYSIS_VIEW 门）；薪资金额明文不入台账。
 * 显式 bean 名。
 */
@Slf4j
@RestController("hrReportController")
@RequestMapping("/hr/report")
@RequiredArgsConstructor
public class HrReportController {

    private final ReportService reportService;

    /** 报表预览数据（month 可选，月报类缺省回最新可选月） */
    @SaCheckPermission("hr:analysis:view")
    @GetMapping("/{key}")
    public R<ReportVo> report(@PathVariable String key,
                              @RequestParam(required = false) String month) {
        return R.ok(reportService.report(key, month));
    }

    /** 报表导出（CSV 文本出参前端 Blob 落盘；cols 逗号分隔勾选列键缺省全列；导出+留痕同事务） */
    @SaCheckPermission("hr:analysis:view")
    @GetMapping("/{key}/export")
    public R<ReportExportVo> export(@PathVariable String key,
                                    @RequestParam(required = false) String month,
                                    @RequestParam(required = false) String cols) {
        return R.ok(reportService.export(key, month, cols));
    }
}

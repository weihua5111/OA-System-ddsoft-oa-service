package org.flowengine.hr.application.analysis.service;

import org.flowengine.hr.application.analysis.vo.ReportExportVo;
import org.flowengine.hr.application.analysis.vo.ReportVo;

/**
 * 报表中心应用服务接口（B4-T1，六标准报表）。
 * 20261117-chenweihua：列定义/行投影/掩码照前端 report/definitions.ts 冻结口径；
 * 权限门 hr:analysis:view 由 Controller 拦截；deptManager 本部门子树服务层过滤；
 * 导出只投影勾选列 + changeLog 留痕（薪资金额明文不入台账）。
 */
public interface ReportService {

    /**
     * 报表预览数据：key 白名单 6 值（roster/transfer/attendance/payroll/recruit/training），
     * month 可选（月报类缺省回最新可选月，非法/失效月回最新月——report.vue watch 口径）。
     */
    ReportVo report(String key, String month);

    /**
     * 报表导出（CSV 文本出参，前端 Blob 落盘）：cols 逗号分隔勾选列键（缺省全列），
     * 导出+留痕同事务；空数据/零勾选列拒绝（零导出零留痕，前端 onExport 同口径）。
     */
    ReportExportVo export(String key, String month, String cols);
}

package org.flowengine.hr.application.analysis.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 报表导出出参（B4-T1，GET /hr/report/{key}/export）。
 * 20261117-chenweihua：导出照前端 report.vue onExport 口径——只投影勾选列、
 * null 落空串、薪资列与预览同一掩码投影（****）；文件形态 CSV（UTF-8 BOM，
 * 实施计划 B4-T1「ExcelJS 后端等价或 CSV 照前端口径」裁决，hr 模块不引 excel 依赖），
 * content 由前端 Blob 落盘（银行导出 bankExport R<Vo> 先例同形态）。
 * 导出留痕 changeLog 只落报表类型/月份/行数（薪资金额明文不入台账，
 * deptManager 可见台账——bank-export T5 C1 口径）；落盘异常由前端承接，
 * 服务端导出+留痕同事务（失败即零留痕可重试）。
 */
@Data
public class ReportExportVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 报表 key */
    private String key;

    /** 报表中文名 */
    private String label;

    /** 导出月 yyyy-MM（全量台账报表空串） */
    private String month;

    /** 文件名（报表中文名[-月份].csv，前端 exportRows filename 同口径） */
    private String fileName;

    /** 导出行数（=rows.size，留痕 after 同源） */
    private int count;

    /** CSV 文本（UTF-8 BOM 开头，Excel 直接打开不乱码；首行列标题，只含勾选列） */
    private String content;
}

package org.flowengine.admin.application.business.vo;

import cn.idev.excel.annotation.ExcelProperty;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 合同导入行
 *
 * <p>20261104-chenweihua 说明：</p>
 * <ul>
 *   <li>所有列一律声明为 String，日期与金额交由 {@code SysContractAppService} 显式解析。
 *       若直接声明 LocalDate/BigDecimal，EasyExcel 对「日期格式的单元格」和「手打的 2026/11/4」
 *       会走两套转换器，解析失败时抛出的是框架异常，用户看不到是第几行哪一列填错了；</li>
 *   <li>字典列（合同类型/付款类型/合同状态）同时接受码值与中文名，模板里预填中文名；</li>
 *   <li>负责人列填用户ID。库里 principal 是 bigint，只按ID关联才能和人员选择器、
 *       「我负责的」筛选保持一致，填姓名无法反查（会引入一次跨模块的用户查询）。</li>
 * </ul>
 */
@Data
public class SysContractImportVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 可空：留空由后端按 HT+yyyyMMdd+4位流水自动生成 */
    @ExcelProperty(value = "合同编号")
    private String no;

    @ExcelProperty(value = "合同名称*")
    private String name;

    @ExcelProperty(value = "合同类型")
    private String type;

    @ExcelProperty(value = "付款类型")
    private String paymentType;

    @ExcelProperty(value = "合同状态")
    private String status;

    @ExcelProperty(value = "合同金额")
    private String contractMoney;

    @ExcelProperty(value = "负责人用户ID")
    private String principal;

    @ExcelProperty(value = "甲方")
    private String partyA;

    @ExcelProperty(value = "乙方")
    private String partyB;

    @ExcelProperty(value = "开始日期")
    private String startTime;

    @ExcelProperty(value = "结束日期")
    private String endTime;

    @ExcelProperty(value = "签署日期")
    private String signTime;

    @ExcelProperty(value = "备注")
    private String remark;
}

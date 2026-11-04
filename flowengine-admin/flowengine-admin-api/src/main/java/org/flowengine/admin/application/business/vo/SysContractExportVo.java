package org.flowengine.admin.application.business.vo;

import cn.idev.excel.annotation.ExcelProperty;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 合同导出行
 *
 * <p>20261104-chenweihua 说明：类型/付款类型/状态在这里已经翻成中文，日期一律格式化成
 * yyyy-MM-dd 字符串。原因是导出的目的是「拿到就能看」，把字典码值写进 Excel 只会让业务方
 * 再去查一遍字典；而 LocalDate 交给 EasyExcel 转换时，单元格格式取决于运行机的区域设置，
 * 同一份代码在不同机器上会导出 2026-11-04 或 11/04/2026 两种样子。</p>
 */
@Data
public class SysContractExportVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @ExcelProperty(value = "合同编号")
    private String no;

    @ExcelProperty(value = "合同名称")
    private String name;

    @ExcelProperty(value = "合同类型")
    private String type;

    @ExcelProperty(value = "付款类型")
    private String paymentType;

    @ExcelProperty(value = "合同状态")
    private String status;

    @ExcelProperty(value = "合同金额")
    private BigDecimal contractMoney;

    @ExcelProperty(value = "已收金额")
    private BigDecimal gathering;

    @ExcelProperty(value = "已付金额")
    private BigDecimal payment;

    @ExcelProperty(value = "负责人")
    private String principalName;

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

    @ExcelProperty(value = "合同期限")
    private String autoTime;

    @ExcelProperty(value = "备注")
    private String remark;
}

package org.flowengine.api.market.product.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 订单导出 Excel VO
 *
 * @author 陈伟华
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderExcelVO {

    @ExcelProperty("订单号")
    @ColumnWidth(20)
    private String orderNo;

    @ExcelProperty("产品名称")
    @ColumnWidth(30)
    private String productName;

    @ExcelProperty("产品图片")
    @ColumnWidth(20)
    private String productImage;

    @ExcelProperty("规格")
    @ColumnWidth(20)
    private String priceName;

    @ExcelProperty("数量")
    @ColumnWidth(10)
    private Integer quantity;

    @ExcelProperty("单价")
    @ColumnWidth(15)
    private java.math.BigDecimal unitPrice;

    @ExcelProperty("总价")
    @ColumnWidth(15)
    private java.math.BigDecimal totalAmount;

    @ExcelProperty("优惠金额")
    @ColumnWidth(15)
    private java.math.BigDecimal discountAmount;

    @ExcelProperty("实付金额")
    @ColumnWidth(15)
    private java.math.BigDecimal payAmount;

    @ExcelProperty("订单状态")
    @ColumnWidth(15)
    private String orderStatus;

    @ExcelProperty("支付状态")
    @ColumnWidth(15)
    private String payStatus;

    @ExcelProperty("支付方式")
    @ColumnWidth(15)
    private String payMethod;

    @ExcelProperty("支付时间")
    @ColumnWidth(20)
    private String payTime;

    @ExcelProperty("买家ID")
    @ColumnWidth(15)
    private String buyerId;

    @ExcelProperty("买家名称")
    @ColumnWidth(15)
    private String buyerName;

    @ExcelProperty("买家手机")
    @ColumnWidth(15)
    private String buyerPhone;

    @ExcelProperty("买家地址")
    @ColumnWidth(40)
    private String buyerAddress;

    @ExcelProperty("核销码")
    @ColumnWidth(20)
    private String verifyCode;

    @ExcelProperty("核销时间")
    @ColumnWidth(20)
    private String writeoffTime;

    @ExcelProperty("核销人")
    @ColumnWidth(15)
    private String writeoffBy;

    @ExcelProperty("备注")
    @ColumnWidth(30)
    private String remark;

    @ExcelProperty("来源")
    @ColumnWidth(15)
    private String source;

    @ExcelProperty("订单类型")
    @ColumnWidth(15)
    private String orderType;

    @ExcelProperty("创建时间")
    @ColumnWidth(20)
    private String createTime;

    @ExcelProperty("创建人")
    @ColumnWidth(15)
    private String createBy;
}
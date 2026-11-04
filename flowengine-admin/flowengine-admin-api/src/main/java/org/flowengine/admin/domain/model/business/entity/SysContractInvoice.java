package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 合同发票实体
 *
 * <p>20261104-chenweihua 字段与前端 {@code InvoiceItem}（types.ts:734）逐一对应，
 * 靠 MyBatis-Plus 的驼峰自动映射直出 JSON，不写 VO：这一族子资源有六组二十八个接口，
 * 每组再配一套 VO + Convert 就是两百多行纯翻译代码，且前端加一个字段要改四处。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_invoice")
public class SysContractInvoice implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 发票方向：开票 */
    public static final String TYPE_ISSUE = "issue";

    /** 发票方向：收票 */
    public static final String TYPE_RECEIVE = "receive";

    /** 发票状态：待处理 */
    public static final String STATUS_PENDING = "pending";

    /** 发票状态：已完成 */
    public static final String STATUS_COMPLETED = "completed";

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long contractId;

    /** issue-开票，receive-收票 */
    private String type;

    /** special-专票，normal-普票 */
    private String invoiceType;

    /** 发票抬头 */
    private String title;

    private BigDecimal taxRate;
    private BigDecimal amount;
    private BigDecimal taxAmount;
    private String invoiceNo;
    private LocalDate invoiceDate;

    /** pending-待认证，certified-已认证，rejected-认证失败 */
    private String certifyStatus;

    private LocalDate certifyDate;

    /** 是否红冲：前端传 boolean，列也是 boolean，不做 0/1 翻译 */
    private Boolean redFlushed;

    private LocalDate redFlushDate;

    private String status;
    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;
}

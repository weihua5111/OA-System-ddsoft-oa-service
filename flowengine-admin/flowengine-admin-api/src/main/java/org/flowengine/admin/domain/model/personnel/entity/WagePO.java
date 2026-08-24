package org.flowengine.admin.domain.model.personnel.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 工资单主表实体
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("oa_wage")
public class WagePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 工资单编号*/
    private String wageNo;

    /** 工资单标题*/
    private String title;

    /** 工资月份 */
    private LocalDate wageMonth;

    /** 员工人数 */
    private Integer totalCount;

    /** 工资总金额 */
    private BigDecimal totalAmount;

    /** 状态: 0-草稿 1-已发布*/
    private String status;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 发布人ID */
    private String publishBy;

    /** 发布人姓名*/
    private String publishByName;

    /** 存放说明 */
    private String description;

    /** 附件(多文件JSON) */
    private String attachments;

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

    private String tenantCode;

    public static final String STATUS_DRAFT = "0";
    public static final String STATUS_PUBLISHED = "1";
}

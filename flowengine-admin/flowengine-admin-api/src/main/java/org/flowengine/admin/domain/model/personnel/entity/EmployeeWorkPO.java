package org.flowengine.admin.domain.model.personnel.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 员工工作经历实体
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("oa_employee_work")
public class EmployeeWorkPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 员工ID */
    private String employeeId;

    /** 公司名称 */
    private String companyName;

    /** 岗位名称 */
    private String postName;

    /** 开始日期?*/
    private LocalDate startDate;

    /** 结束日期 */
    private LocalDate endDate;

    /** 工作描述 */
    private String description;

    /** 排序号*/
    private Integer sortOrder;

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
}

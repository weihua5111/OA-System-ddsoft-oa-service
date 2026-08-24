package org.flowengine.admin.domain.model.personnel.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 员工家庭成员实体
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("oa_employee_family")
public class EmployeeFamilyPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 员工ID */
    private String employeeId;

    /** 姓名 */
    private String name;

    /** 与本人关系 */
    private String relation;

    /** 联系电话 */
    private String phone;

    /** 出生日期 */
    private LocalDate birthday;

    /** 工作单位 */
    private String workUnit;

    /** 备注/描述 */
    private String description;

    /** 排序号 */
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

package org.flowengine.admin.domain.model.personnel.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 员工学历信息实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_employee_education")
public class EmployeeEducationPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 员工ID */
    private String employeeId;

    /** 学历 */
    private String education;

    /** 毕业院校 */
    private String school;

    /** 专业 */
    private String major;

    /** 学历类型 */
    private String educationType;

    /** 学位 */
    private String degree;

    /** 学位类型 */
    private String degreeType;

    /** 入学日期 */
    private LocalDate startDate;

    /** 毕业日期 */
    private LocalDate endDate;

    /** 是否最高学历 */
    private Boolean isHighest;

    /** 证书编号 */
    private String certificateNo;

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

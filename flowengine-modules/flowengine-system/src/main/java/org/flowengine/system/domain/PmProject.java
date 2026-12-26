package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** PM 项目主表映射，供项目查询、计划草稿与状态机迁移共用。 */
@Data
@TableName("pm_project")
public class PmProject implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String projectCode;
    private String projectKey;
    private String name;
    private String status;
    private Long managerId;
    private String managerName;
    private Long deptId;
    private String description;
    private Integer progress;
    private BigDecimal budgetTotal;
    private LocalDate plannedStart;
    private LocalDate plannedEnd;
    private String reviewNote;
    private Integer version;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}

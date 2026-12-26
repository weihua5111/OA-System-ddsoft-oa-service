package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** PM 问题日志映射，供风险域查询关联问题口径。 */
@Data
@TableName("pm_issue")
public class PmIssue implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long projectId;
    private String issueCode;
    private String title;
    private String description;
    private String issueType;
    private String priority;
    private String status;
    private Long riskId;
    private Integer version;
    private String tenantId;
    private String delFlag;
}

package org.flowengine.application.oaproject.project.vo;

import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 项目视图对象
 *
 * @author 陈伟华
 */
@Data
public class ProjectVO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID */
    private Long id;

    /** 项目名称 */
    private String projectName;

    /** 项目描述 */
    private String description;

    /** 项目负责人 */
    private String leader;

    /** 联系电话 */
    private String phone;

    /** 项目状态 */
    private String status;

    /** 起始日期 */
    private String startDate;

    /** 结束日期 */
    private String endDate;

    /** 租户ID */
    private String tenantId;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}

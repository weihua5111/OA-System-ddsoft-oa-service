package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 甘特图任务更新DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class GanttTaskUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 任务ID */
    private String id;

    /** 开始日期 */
    private String startDate;

    /** 结束日期 */
    private String endDate;

    /** 进度 */
    private Integer progress;

    /** 负责人ID */
    private String managerId;
}

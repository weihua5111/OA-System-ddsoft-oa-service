package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 甘特图配置DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class GanttConfigDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID */
    private String projectId;

    /** 视图模式 */
    private String viewMode;

    /** 是否显示完成日期 */
    private Boolean showFinishDate;

    /** 是否显示负责人 */
    private Boolean showManager;

    /** 是否显示进度 */
    private Boolean showProgress;

    /** 时间范围开始 */
    private String rangeStart;

    /** 时间范围结束 */
    private String rangeEnd;
}

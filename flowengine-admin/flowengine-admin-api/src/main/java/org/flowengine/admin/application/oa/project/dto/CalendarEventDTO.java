package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 日历事件DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class CalendarEventDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 事件ID */
    private String id;

    /** 项目ID */
    private String projectId;

    /** 项目名称 */
    private String projectName;

    /** 事件标题 */
    private String title;

    /** 事件类型 */
    private String type;

    /** 日期 */
    private String date;

    /** 时间 */
    private String time;

    /** 颜色 */
    private String color;

    /** 负责人 */
    private String assigneeName;

    /** 负责人头像 */
    private String assigneePhoto;
}

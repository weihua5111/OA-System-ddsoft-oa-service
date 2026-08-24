package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 任务月历DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TaskMonthDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 日期 */
    private String date;

    /** 任务数量 */
    private Integer count;
}

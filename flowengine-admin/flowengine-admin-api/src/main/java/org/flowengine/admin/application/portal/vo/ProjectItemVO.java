package org.flowengine.admin.application.portal.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 项目项VO
 */
@Data
public class ProjectItemVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID */
    private String id;

    /** 项目名称 */
    private String name;

    /** 负责人 */
    private String leaderName;

    /** 进度 */
    private Integer progress;

    /** 状态 */
    private String status;

    /** 截止日期 */
    private String deadline;

    /** 更新时间 */
    private String updateTime;
}

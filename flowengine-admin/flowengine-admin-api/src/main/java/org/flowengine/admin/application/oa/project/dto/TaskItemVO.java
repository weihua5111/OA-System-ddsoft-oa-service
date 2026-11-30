package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 前端任务项VO
 * 与前端 home.ts TaskItem 接口对齐
 *
 */
@Data
public class TaskItemVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String taskName;
    private String priority;
    private String status;
    private String assigneeName;
    private String assigneeAvatar;
    private String dueTime;
}

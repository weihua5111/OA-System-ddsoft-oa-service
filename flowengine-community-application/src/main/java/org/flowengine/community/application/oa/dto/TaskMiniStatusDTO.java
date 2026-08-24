package org.flowengine.community.application.oa.dto;

import java.time.LocalDateTime;

/**
 * TaskMini 任务状态操作DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class TaskMiniStatusDTO {

    /** 任务ID */
    private String id;

    /** 任务状态: 0全部 1待分配 2未开始 3进行中 4已超时 5已完成 9已暂停 */
    private Integer status;

    /** 操作人ID */
    private String userId;

    public TaskMiniStatusDTO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }
}

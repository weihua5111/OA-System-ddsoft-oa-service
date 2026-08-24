package org.flowengine.oaproject.project.domain.model;

import lombok.Data;
import lombok.Builder;

import java.time.LocalDateTime;

/**
 * 项目聚合根（DDD核心）
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
@Data
@Builder
public class Project {

    private Long id;

    private String projectNo;

    private String projectName;

    private String projectDesc;

    private String status;

    private Integer progress;

    private String color;

    private LocalDateTime startDate;

    private LocalDateTime endDate;

    private LocalDateTime finishDate;

    private Long parentId;

    private String isSubProject;

    private Integer starLevel;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /**
     * 状态变更
     */
    public void changeStatus(String newStatus) {
        this.status = newStatus;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 更新进度
     */
    public void updateProgress(int progress) {
        if (progress < 0 || progress > 100) {
            throw new IllegalArgumentException("进度必须在0-100之间");
        }
        this.progress = progress;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 完成任务
     */
    public void complete() {
        this.status = "3";
        this.progress = 100;
        this.finishDate = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 是否可编辑
     */
    public boolean canEdit() {
        return !"3".equals(this.status);
    }
}

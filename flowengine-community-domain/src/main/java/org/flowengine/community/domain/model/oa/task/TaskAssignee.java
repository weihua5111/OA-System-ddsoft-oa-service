package org.flowengine.community.domain.model.oa.task;

import java.time.LocalDateTime;

/**
 * 任务分配聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class TaskAssignee {

    private Long id;
    private Long taskId;
    private Long userId;
    private String userName;
    private String userPhoto;
    private Long deptId;
    private String deptName;
    private String workerType;
    private String role;
    private Integer sort;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    public TaskAssignee() {
    }

    public TaskAssignee(Long id) {
        this.id = id;
    }

    public static TaskAssignee create(Long taskId, Long userId, String userName, String workerType) {
        TaskAssignee assignee = new TaskAssignee();
        assignee.taskId = taskId;
        assignee.userId = userId;
        assignee.userName = userName;
        assignee.workerType = workerType;
        return assignee;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getUserPhoto() { return userPhoto; }
    public void setUserPhoto(String userPhoto) { this.userPhoto = userPhoto; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
    public String getWorkerType() { return workerType; }
    public void setWorkerType(String workerType) { this.workerType = workerType; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}

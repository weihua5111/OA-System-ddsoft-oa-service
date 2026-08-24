package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 任务日志DTO
 *
 * @author 陈伟华
 */
public class TaskLogDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private String tableId;
    private String userId;
    private String userName;
    private String memo;
    private String createDate;

    public TaskLogDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTableId() { return tableId; }
    public void setTableId(String tableId) { this.tableId = tableId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }

    public String getCreateDate() { return createDate; }
    public void setCreateDate(String createDate) { this.createDate = createDate; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskLogDTO that = (TaskLogDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "TaskLogDTO{id='" + id + "', userName='" + userName + "'}"; }
}

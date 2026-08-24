package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 任务成员关系DTO
 *
 * @author 陈伟华
 */
public class TaskWorkerDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private Integer type;
    private TaskMemberDTO teamWorker;

    public TaskWorkerDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public Integer getType() { return type; }
    public void setType(Integer type) { this.type = type; }

    public TaskMemberDTO getTeamWorker() { return teamWorker; }
    public void setTeamWorker(TaskMemberDTO teamWorker) { this.teamWorker = teamWorker; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskWorkerDTO that = (TaskWorkerDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "TaskWorkerDTO{id='" + id + "', type=" + type + '}'; }
}

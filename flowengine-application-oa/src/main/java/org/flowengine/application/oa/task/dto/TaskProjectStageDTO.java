package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 项目阶段DTO
 *
 * @author 陈伟华
 */
public class TaskProjectStageDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private String stageName;

    public TaskProjectStageDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getStageName() { return stageName; }
    public void setStageName(String stageName) { this.stageName = stageName; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskProjectStageDTO that = (TaskProjectStageDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "TaskProjectStageDTO{id='" + id + "', stageName='" + stageName + "'}"; }
}

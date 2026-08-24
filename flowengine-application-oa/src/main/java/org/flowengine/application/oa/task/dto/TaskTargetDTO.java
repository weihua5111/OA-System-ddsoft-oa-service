package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 任务目标DTO
 *
 * @author 陈伟华
 */
public class TaskTargetDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private String target;
    private String stageName;
    private List<TaskTargetResultDTO> oaTaskTargetResultList;

    public TaskTargetDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTarget() { return target; }
    public void setTarget(String target) { this.target = target; }

    public String getStageName() { return stageName; }
    public void setStageName(String stageName) { this.stageName = stageName; }

    public List<TaskTargetResultDTO> getOaTaskTargetResultList() { return oaTaskTargetResultList; }
    public void setOaTaskTargetResultList(List<TaskTargetResultDTO> oaTaskTargetResultList) { this.oaTaskTargetResultList = oaTaskTargetResultList; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskTargetDTO that = (TaskTargetDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "TaskTargetDTO{id='" + id + "', target='" + target + "'}"; }
}

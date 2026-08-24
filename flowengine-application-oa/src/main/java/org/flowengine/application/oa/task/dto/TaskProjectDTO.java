package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 任务项目DTO
 *
 * @author 陈伟华
 */
public class TaskProjectDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private String name;

    public TaskProjectDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskProjectDTO that = (TaskProjectDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "TaskProjectDTO{id='" + id + "', name='" + name + "'}"; }
}

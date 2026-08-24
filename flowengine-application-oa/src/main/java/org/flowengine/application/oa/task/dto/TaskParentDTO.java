package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 任务父级DTO
 *
 * @author 陈伟华
 */
public class TaskParentDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private String title;

    public TaskParentDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskParentDTO that = (TaskParentDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "TaskParentDTO{id='" + id + "', title='" + title + "'}"; }
}

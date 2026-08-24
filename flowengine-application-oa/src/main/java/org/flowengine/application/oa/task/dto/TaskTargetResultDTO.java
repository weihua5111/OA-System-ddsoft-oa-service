package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 任务目标结果DTO
 *
 * @author 陈伟华
 */
public class TaskTargetResultDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private String value;

    public TaskTargetResultDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskTargetResultDTO that = (TaskTargetResultDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "TaskTargetResultDTO{id='" + id + "', value='" + value + "'}"; }
}

package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 任务成员DTO
 *
 * @author 陈伟华
 */
public class TaskMemberDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private String name;
    private String photo;

    public TaskMemberDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPhoto() { return photo; }
    public void setPhoto(String photo) { this.photo = photo; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskMemberDTO that = (TaskMemberDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "TaskMemberDTO{id='" + id + "', name='" + name + "'}"; }
}

package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议部门DTO（MeetingDetailDTO专用）
 */
public class MeetingDetailDeptDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String deptId;
    private String name;
    private String title;

    public MeetingDetailDeptDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getDeptId() { return deptId; }
    public void setDeptId(String deptId) { this.deptId = deptId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingDetailDeptDTO that = (MeetingDetailDeptDTO) o;
        return Objects.equals(id, that.id) && Objects.equals(deptId, that.deptId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, deptId);
    }

    @Override
    public String toString() {
        return "MeetingDetailDeptDTO{" +
                "id='" + id + '\'' +
                ", deptId='" + deptId + '\'' +
                ", name='" + name + '\'' +
                '}';
    }
}

package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议参与部门DTO
 *
 * @author 陈伟华
 */
public class MeetingDeptCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String type;
    private String deptId;

    public MeetingDeptCreateDTO() {}

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getDeptId() { return deptId; }
    public void setDeptId(String deptId) { this.deptId = deptId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingDeptCreateDTO that = (MeetingDeptCreateDTO) o;
        return Objects.equals(type, that.type) && Objects.equals(deptId, that.deptId);
    }

    @Override
    public int hashCode() { return Objects.hash(type, deptId); }

    @Override
    public String toString() { return "MeetingDeptCreateDTO{type='" + type + "', deptId='" + deptId + "'}"; }
}

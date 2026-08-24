package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议参与部门DTO
 */
public class MeetingDeptDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 部门ID */
    private String deptId;

    /** 部门名称 */
    private String deptName;

    public MeetingDeptDTO() {}

    public String getDeptId() { return deptId; }
    public void setDeptId(String deptId) { this.deptId = deptId; }

    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingDeptDTO that = (MeetingDeptDTO) o;
        return Objects.equals(deptId, that.deptId) &&
                Objects.equals(deptName, that.deptName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(deptId, deptName);
    }

    @Override
    public String toString() {
        return "MeetingDeptDTO{" +
                "deptId='" + deptId + '\'' +
                ", deptName='" + deptName + '\'' +
                '}';
    }
}

package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议统计DTO
 */
public class MeetingCountDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 状态 */
    private String status;

    /** 数量 */
    private Long count;

    public MeetingCountDTO() {}

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getCount() { return count; }
    public void setCount(Long count) { this.count = count; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingCountDTO that = (MeetingCountDTO) o;
        return Objects.equals(status, that.status) &&
                Objects.equals(count, that.count);
    }

    @Override
    public int hashCode() {
        return Objects.hash(status, count);
    }

    @Override
    public String toString() {
        return "MeetingCountDTO{" +
                "status='" + status + '\'' +
                ", count=" + count +
                '}';
    }
}

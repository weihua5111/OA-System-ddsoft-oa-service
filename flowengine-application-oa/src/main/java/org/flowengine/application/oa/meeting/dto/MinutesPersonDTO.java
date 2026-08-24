package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议纪要参与人DTO
 */
public class MinutesPersonDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String userId;
    private String type;

    public MinutesPersonDTO() {}

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MinutesPersonDTO that = (MinutesPersonDTO) o;
        return Objects.equals(userId, that.userId) && Objects.equals(type, that.type);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, type);
    }

    @Override
    public String toString() {
        return "MinutesPersonDTO{" +
                "userId='" + userId + '\'' +
                ", type='" + type + '\'' +
                '}';
    }
}

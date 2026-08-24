package org.flowengine.oaproject.meeting.application.dto;

public class MeetingUpdateDTO extends MeetingCreateDTO {

    private Long id;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
}

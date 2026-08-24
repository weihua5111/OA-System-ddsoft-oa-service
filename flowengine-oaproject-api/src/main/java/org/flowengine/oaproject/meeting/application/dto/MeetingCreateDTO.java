package org.flowengine.oaproject.meeting.application.dto;

import jakarta.validation.constraints.NotBlank;

public class MeetingCreateDTO {

    @NotBlank
    private String title;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }
}

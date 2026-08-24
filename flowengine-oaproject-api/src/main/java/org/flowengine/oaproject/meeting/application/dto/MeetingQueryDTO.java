package org.flowengine.oaproject.meeting.application.dto;

import jakarta.validation.constraints.Min;

public class MeetingQueryDTO {

    private Integer pageNo = 1;
    private Integer pageSize = 10;

    @Min(1)
    public Integer getPageNo() {
        return pageNo;
    }

    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo;
    }

    @Min(1)
    public Integer getPageSize() {
        return pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }
}

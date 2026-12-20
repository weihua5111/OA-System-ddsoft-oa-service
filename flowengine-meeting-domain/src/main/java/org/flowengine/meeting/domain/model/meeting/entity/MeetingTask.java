package org.flowengine.meeting.domain.model.meeting.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 会议任务，独立真相源。external_task_id 弱关联 collab-task，不双向同步。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MeetingTask extends MeetingBaseEntity {

    private Long meetingId;
    private String title;
    private String assignee;
    private String dept;
    private LocalDate dueDate;
    private String status = "todo";
    private String priority = "medium";
    private String source;
    private String description;
    private LocalDateTime doneTime;
    private String externalTaskId;
}

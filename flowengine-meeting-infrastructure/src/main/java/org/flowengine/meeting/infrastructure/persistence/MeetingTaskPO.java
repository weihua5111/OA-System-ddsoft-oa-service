package org.flowengine.meeting.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * mt_task 持久化对象；JSONB 列以 String 承载，转换在 RepositoryImpl 完成。
 */
@Data
@TableName("mt_task")
public class MeetingTaskPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long meetingId;
    private String title;
    private String assignee;
    private String dept;
    private LocalDate dueDate;
    private String status;
    private String priority;
    private String source;
    private String description;
    private LocalDateTime doneTime;
    private String externalTaskId;
    private String tenantId;
    private String delFlag;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}

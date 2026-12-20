package org.flowengine.meeting.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * mt_meeting 持久化对象；JSONB 列以 String 承载，转换在 RepositoryImpl 完成。
 */
@Data
@TableName("mt_meeting")
public class MeetingPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String code;
    private String title;
    private String type;
    private String status;
    private Long roomId;
    private LocalDate useDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private LocalDate deadline;
    private String host;
    private String recorder;
    private String content;
    private String noticeChannels;
    private Integer remindMinutes;
    private String signinCode;
    private LocalDateTime archivedAt;
    private String tenantId;
    private String delFlag;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}

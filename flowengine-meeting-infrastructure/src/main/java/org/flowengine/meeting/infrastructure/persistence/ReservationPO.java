package org.flowengine.meeting.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * mt_reservation 持久化对象；JSONB 列以 String 承载，转换在 RepositoryImpl 完成。
 */
@Data
@TableName("mt_reservation")
public class ReservationPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long roomId;
    private LocalDate useDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String title;
    private String owner;
    private Long ownerId;
    private String dept;
    private String services;
    private String source;
    private Long meetingId;
    private String status;
    private String requestId;
    private String tenantId;
    private String delFlag;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}

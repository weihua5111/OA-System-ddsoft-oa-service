package org.flowengine.meeting.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * mt_room 持久化对象；JSONB 列以 String 承载，转换在 RepositoryImpl 完成。
 */
@Data
@TableName("mt_room")
public class MeetingRoomPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;
    private String building;
    private String floor;
    private Integer capacity;
    private String devices;
    private String services;
    private String images;
    private Integer photos;
    private String openDays;
    private String openBegin;
    private String openEnd;
    private String status;
    private Integer sort;
    private String remark;
    private String tenantId;
    private String delFlag;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}

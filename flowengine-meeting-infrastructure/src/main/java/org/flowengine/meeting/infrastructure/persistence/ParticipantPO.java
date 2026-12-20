package org.flowengine.meeting.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * mt_participant 持久化对象；JSONB 列以 String 承载，转换在 RepositoryImpl 完成。
 */
@Data
@TableName("mt_participant")
public class ParticipantPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long meetingId;
    private String name;
    private String dept;
    private String role;
    private String reply;
    private Boolean signin;
    private Long userId;
    private Long deptId;
    private String tenantId;
    private String delFlag;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}

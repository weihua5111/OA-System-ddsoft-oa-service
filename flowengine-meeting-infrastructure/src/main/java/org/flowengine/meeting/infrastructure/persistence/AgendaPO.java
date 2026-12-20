package org.flowengine.meeting.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * mt_agenda 持久化对象；JSONB 列以 String 承载，转换在 RepositoryImpl 完成。
 */
@Data
@TableName("mt_agenda")
public class AgendaPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long meetingId;
    private Integer sort;
    private String title;
    private String speaker;
    private String dept;
    private Integer minutes;
    private String conclusion;
    private Boolean done;
    private String files;
    private String tenantId;
    private String delFlag;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}

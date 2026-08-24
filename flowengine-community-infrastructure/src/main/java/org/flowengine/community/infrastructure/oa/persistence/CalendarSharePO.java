package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 日历分享PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_calendar_share")
public class CalendarSharePO extends OaBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableField("calendar_id")
    private Long calendarId;

    @TableField("owner_id")
    private Long ownerId;

    @TableField("target_id")
    private Long targetId;

    @TableField("share_type")
    private String shareType;

    @TableField("share_level")
    private String shareLevel;

    @TableField("memo")
    private String memo;

    @TableField("share_time")
    private LocalDateTime shareTime;
}

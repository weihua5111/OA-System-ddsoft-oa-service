package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 群公告已读记录持久化对象（M4 im I1 批：字段与注解逐字承接纯化前 {@code ImGroupAnnouncementRead} 实体）。
 */
@Data
@TableName("im_group_announcement_read")
public class ImGroupAnnouncementReadPO {

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /** 公告ID */
    private String announcementId;

    /** 群ID */
    private String groupId;

    /** 已读用户ID（字符串口径，与 IM 成员ID一致） */
    private String userId;

    /** 首次已读时间 */
    private LocalDateTime readTime;

    /** 租户编号 */
    private String tenantId;
}

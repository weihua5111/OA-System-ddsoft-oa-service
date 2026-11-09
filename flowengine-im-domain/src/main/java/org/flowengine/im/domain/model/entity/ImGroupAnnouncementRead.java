package org.flowengine.im.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 群公告已读记录实体。
 * <p>同一用户对同一公告只保留一条记录（表上有唯一约束），用于统计「已读人数」。
 *
 * @author 陈伟华
 * @date 2026-11-09
 */
@Data
@TableName("im_group_announcement_read")
public class ImGroupAnnouncementRead {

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

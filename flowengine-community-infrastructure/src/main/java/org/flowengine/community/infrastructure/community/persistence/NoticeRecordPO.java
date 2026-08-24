package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 通知记录 PO - 对应表 fe_community_notice_record
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_community_notice_record")
public class NoticeRecordPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 通知ID
     */
    @TableField("notice_id")
    private Long noticeId;

    /**
     * 用户ID
     */
    @TableField("user_id")
    private String userId;

    /**
     * 是否已读：0-未读 1-已读
     */
    @TableField("is_read")
    private String isRead;

    /**
     * 阅读时间
     */
    @TableField("read_time")
    private LocalDateTime readTime;
}

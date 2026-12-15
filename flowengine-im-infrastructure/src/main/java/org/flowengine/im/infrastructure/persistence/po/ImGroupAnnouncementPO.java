package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 群公告持久化对象（M4 im I1 批：字段与注解逐字承接纯化前 {@code ImGroupAnnouncement} 实体）。
 */
@Data
@TableName("im_group_announcement")
public class ImGroupAnnouncementPO {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String groupId;
    private String content;
    private String publisherId;
    private String publisherName;
    private LocalDateTime publishTime;
    private Boolean deleted = false;
}

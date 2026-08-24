package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.community.infrastructure.community.persistence.CommunityBasePO;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 信息通知公告表（对齐旧表 community_notice）
 * <p>
 * 系统消息/公告，type 区分消息类别，sourceType 区分来源域。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_notice")
public class InfoNoticePO extends CommunityBasePO {

    /** 消息类型(如notice公告/reply回复提醒等) */
    private String type;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 来源类型(如ARTICLE/REPLY等) */
    private String sourceType;

    /** 来源ID(如文章ID) */
    private String sourceId;

    /** 触发用户ID */
    private String sourceUserId;

    /** 触发用户名 */
    private String sourceUserName;

    /** 接收用户ID(为空表示全员) */
    private String targetUserId;

    /** 跳转链接 */
    private String url;

    /** 是否已读(0未读 1已读) */
    private String isRead;

    /** 阅读时间 */
    private LocalDateTime readTime;
}
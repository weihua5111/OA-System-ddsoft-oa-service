package org.flowengine.community.application.info.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * 信息公告/消息 VO
 * <p>
 * 与 {@code InfoNoticePO} 的差别只在 isRead / readTime：PO 上是行级字段，
 * 这里是「当前登录用户视角」的字段。全员公告一行服务多人，PO 那列无法表达每个人
 * 各自的已读状态，必须由 info_notice_read 明细回填；个人消息一人一行，直接取 PO 的值。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@Schema(description = "信息公告/消息")
public class InfoNoticeVO {

    /** 公告ID */
    private String id;

    /** 消息类型(notice公告/audit审核/reply回复提醒等) */
    private String type;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 来源类型(article/reply等) */
    private String sourceType;

    /** 来源业务ID */
    private String sourceId;

    /** 触发用户ID */
    private String sourceUserId;

    /** 触发用户姓名 */
    private String sourceUserName;

    /** 接收用户ID（空串=全员公告） */
    private String targetUserId;

    /** 接收用户姓名（个人消息由 sys_user 回查，全员公告为空） */
    private String targetUserName;

    /** 跳转链接 */
    private String url;

    /** 当前用户是否已读(0未读 1已读) */
    private String isRead;

    /** 当前用户阅读时间（yyyy-MM-dd HH:mm:ss） */
    private String readTime;

    /** 创建时间（yyyy-MM-dd HH:mm:ss） */
    private String createTime;

    /** 已读人数（仅管理端列表对全员公告下发，个人消息为 null 不下发） */
    private Integer readCount;
}

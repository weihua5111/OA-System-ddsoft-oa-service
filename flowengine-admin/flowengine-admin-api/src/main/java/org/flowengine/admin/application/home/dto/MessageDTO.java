package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 消息DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "消息DTO")
public class MessageDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "消息ID")
    private Long id;

    @Schema(description = "消息标题")
    private String title;

    @Schema(description = "消息内容")
    private String content;

    @Schema(description = "消息类型: 1-系统通知, 2-流程通知, 3-任务通知, 4-会议通知, 5-新闻公告")
    private Integer msgType;

    @Schema(description = "消息类型名称")
    private String msgTypeName;

    @Schema(description = "发送者ID")
    private Long senderId;

    @Schema(description = "发送者名称")
    private String senderName;

    @Schema(description = "发送者头像")
    private String senderAvatar;

    @Schema(description = "接收者ID")
    private Long receiverId;

    @Schema(description = "是否已读: 0-未读, 1-已读")
    private String readFlag;

    @Schema(description = "阅读时间")
    private String readTime;

    @Schema(description = "发送时间")
    private String sendTime;

    @Schema(description = "关联业务ID")
    private String businessId;

    @Schema(description = "关联业务类型")
    private String businessType;

    @Schema(description = "消息优先级: 0-普通, 1-重要, 2-紧急")
    private Integer priority;
}

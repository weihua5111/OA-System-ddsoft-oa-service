package org.flowengine.adapter.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通知 DTO
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Data
@Schema(description = "通知信息")
public class NotificationDTO {

    @Schema(description = "通知ID")
    private Long id;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "目标用户ID")
    private String toUserId;

    @Schema(description = "通知内容")
    private String content;

    @Schema(description = "模块编码")
    private String moduleCode;

    @Schema(description = "功能编码")
    private String functionCode;

    @Schema(description = "是否已读 (0-未读 1-已读)")
    private String readFlag;

    @Schema(description = "PC端内容链接")
    private String contentUrl;

    @Schema(description = "移动端内容链接")
    private String appContentUrl;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "模块名称")
    private String moduleName;

    @Schema(description = "功能名称")
    private String functionName;
}
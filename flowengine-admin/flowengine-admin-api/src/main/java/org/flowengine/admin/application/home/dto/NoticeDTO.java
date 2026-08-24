package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 公告DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "公告DTO")
public class NoticeDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "公告ID")
    private Long id;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "内容")
    private String content;

    @Schema(description = "公告类型: 1-通知, 2-公告")
    private Integer noticeType;

    @Schema(description = "公告类型名称")
    private String noticeTypeName;

    @Schema(description = "发布者")
    private String publisher;

    @Schema(description = "发布部门")
    private String deptName;

    @Schema(description = "优先级: 0-普通, 1-重要, 2-紧急")
    private Integer priority;

    @Schema(description = "是否置顶: 0-否, 1-是")
    private String isTop;

    @Schema(description = "是否撤回: 0-否, 1-是")
    private String isWithdraw;

    @Schema(description = "生效时间")
    private String effectiveTime;

    @Schema(description = "失效时间")
    private String expiryTime;

    @Schema(description = "发布时间")
    private String publishTime;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "附件列表")
    private String attachments;
}

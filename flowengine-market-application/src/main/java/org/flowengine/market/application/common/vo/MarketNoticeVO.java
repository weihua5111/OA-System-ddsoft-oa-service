package org.flowengine.market.application.common.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 市场公告VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "市场公告VO")
public class MarketNoticeVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "公告ID")
    private String id;

    @Schema(description = "公告标题")
    private String title;

    @Schema(description = "公告内容")
    private String content;

    @Schema(description = "公告类型")
    private String noticeType;

    @Schema(description = "发布人")
    private String publisher;

    @Schema(description = "状态: 0-草稿 1-已发布 2-已下架")
    private Integer status;

    @Schema(description = "置顶: 0-否 1-是")
    private Integer isTop;

    @Schema(description = "发布时间")
    private LocalDateTime publishTime;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}

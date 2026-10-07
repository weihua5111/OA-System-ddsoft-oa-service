package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 评价出参。
 * 20261007-chenweihua：匿名评价的 evaluatorId 一律置空后才出参，
 * 脱敏放在 VO 层而不是让前端按 isAnonymous 自行隐藏——
 * 前端隐藏的数据仍在响应体里，抓包即可看到，匿名承诺就成了空话。
 */
@Data
@Schema(description = "服务评价")
public class ReviewVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "评价主键")
    private String id;

    @Schema(description = "订单主键")
    private String orderId;

    @Schema(description = "评价人，匿名为空")
    private String evaluatorId;

    @Schema(description = "评价对象类型")
    private String targetType;

    @Schema(description = "评价对象主键")
    private String targetId;

    @Schema(description = "总星级")
    private Integer overallScore;

    @Schema(description = "分项评分 JSON")
    private String scores;

    @Schema(description = "标签 JSON")
    private String tags;

    @Schema(description = "文字评价")
    private String content;

    @Schema(description = "是否匿名")
    private String isAnonymous;

    @Schema(description = "回复内容")
    private String replyContent;

    @Schema(description = "评价时间")
    private LocalDateTime createTime;
}

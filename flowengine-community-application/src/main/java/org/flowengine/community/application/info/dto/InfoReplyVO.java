package org.flowengine.community.application.info.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 信息回复 VO（两级回复树：一级回复含 replyChildren 子列表）
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@Schema(description = "信息回复")
public class InfoReplyVO {

    /** 回复ID */
    private Long id;

    /** 文章ID */
    private Long articleId;

    /** 父回复ID（空为一级回复） */
    private Long replyId;

    /** 回复用户ID */
    private String userId;

    /** 回复用户名 */
    private String userName;

    /** 回复用户头像URL */
    private String userPhoto;

    /** 置顶标志 */
    private String topFlag;

    /** 置顶时间 */
    private java.time.LocalDateTime topDate;

    /** 加精标志 */
    private String eliteFlag;

    /** 加精时间 */
    private java.time.LocalDateTime eliteDate;

    /** 审核状态 */
    private String auditStatus;

    /** 是否被采纳为最佳回复 */
    private String isAcception;

    /** 排序号 */
    private Integer sort;

    /** 创建时间 */
    private java.time.LocalDateTime createTime;

    /** 回复正文（富文本HTML） */
    private String content;

    /** 回复点赞数 */
    private Integer likeNum;

    /** 当前用户是否已点赞(0否 1是) */
    private String isZan;

    /** 回复附件（JSON 数组文本，前端解析后渲染；为空表示无附件） */
    private String fileUrls;

    /** 二级回复列表（一级回复携带） */
    private List<InfoReplyVO> replyChildren;
}
package org.flowengine.admin.application.community.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 问题详情VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "问题详情VO")
public class QuestionVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "问题ID")
    private Long id;

    @Schema(description = "问卷ID")
    private Long questionnaireId;

    @Schema(description = "问题序号")
    private Integer questionNo;

    @Schema(description = "问题类型:single-单选,multiple-多选,input-输入")
    private String questionType;

    @Schema(description = "问题标题")
    private String questionTitle;

    @Schema(description = "问题内容")
    private String content;

    @Schema(description = "问题分类")
    private String category;

    @Schema(description = "标签列表")
    private List<String> tagList;

    @Schema(description = "选项列表")
    private List<String> options;

    @Schema(description = "是否必填:0-否,1-是")
    private String isRequired;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "用户头像")
    private String userAvatar;

    @Schema(description = "问题状态:open-待回答,closed-已关闭")
    private String status;

    @Schema(description = "浏览数量")
    private Integer viewCount;

    @Schema(description = "回答数量")
    private Integer answerCount;

    @Schema(description = "点赞数量")
    private Integer likeCount;

    @Schema(description = "收藏数量")
    private Integer collectCount;

    @Schema(description = "悬赏积分，0 表示无悬赏")
    private Integer rewardPoints;

    @Schema(description = "是否有最佳答案:0-否,1-是")
    private String hasAccepted;

    @Schema(description = "是否置顶:0-否,1-是")
    private String topFlag;

    @Schema(description = "是否加精:0-否,1-是")
    private String eliteFlag;

    @Schema(description = "审核状态:0-待审核,1-通过,2-拒绝")
    private String auditStatus;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "是否已点赞")
    private Boolean isLiked;

    @Schema(description = "是否已收藏")
    private Boolean isCollected;
}

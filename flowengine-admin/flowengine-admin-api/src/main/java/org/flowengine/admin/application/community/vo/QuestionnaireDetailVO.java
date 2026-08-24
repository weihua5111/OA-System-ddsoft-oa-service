package org.flowengine.admin.application.community.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 问卷详情VO包含问题列表
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "问卷详情VO")
public class QuestionnaireDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "问卷ID")
    private Long id;

    @Schema(description = "问卷标题")
    private String title;

    @Schema(description = "问卷描述")
    private String description;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "用户头像")
    private String userAvatar;

    @Schema(description = "问卷状态:draft-草稿,published-已发布,closed-已关闭")
    private String status;

    @Schema(description = "开始时间")
    private String startTime;

    @Schema(description = "结束时间")
    private String endTime;

    @Schema(description = "是否匿名:0-否,1-是")
    private String isAnonymous;

    @Schema(description = "是否允许多选:0-否,1-是")
    private String allowMultiple;

    @Schema(description = "浏览数量")
    private Integer viewCount;

    @Schema(description = "回答数量")
    private Integer answerCount;

    @Schema(description = "发布时间")
    private String publishTime;

    @Schema(description = "关闭时间")
    private String closeTime;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新时间")
    private String updateTime;

    @Schema(description = "问题列表")
    private List<QuestionVO> questions;
}

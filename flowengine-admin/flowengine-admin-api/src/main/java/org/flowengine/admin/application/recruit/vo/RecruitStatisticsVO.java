package org.flowengine.admin.application.recruit.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 招聘统计VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "招聘统计VO")
public class RecruitStatisticsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "招聘信息总数")
    private Integer postTotal;

    @Schema(description = "招聘中的岗位数")
    private Integer recruitingPost;

    @Schema(description = "已招满岗位数")
    private Integer fullPost;

    @Schema(description = "下架岗位数")
    private Integer offlinePost;

    @Schema(description = "简历总数")
    private Integer resumeTotal;

    @Schema(description = "待审核简历数")
    private Integer pendingResume;

    @Schema(description = "已通过简历数")
    private Integer passedResume;

    @Schema(description = "未通过简历数")
    private Integer rejectedResume;

    @Schema(description = "今日投递数")
    private Integer todayApply;

    @Schema(description = "面试安排总数")
    private Integer interviewTotal;

    @Schema(description = "待面试数")
    private Integer pendingInterview;

    @Schema(description = "已完成面试数")
    private Integer completedInterview;

    @Schema(description = "已取消面试数")
    private Integer cancelledInterview;

    @Schema(description = "热门岗位列表")
    private List<?> hotPosts;
}

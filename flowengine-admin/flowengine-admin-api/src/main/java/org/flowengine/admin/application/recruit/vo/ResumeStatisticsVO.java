package org.flowengine.admin.application.recruit.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 简历统计VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "简历统计VO")
public class ResumeStatisticsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "简历总数")
    private Integer total;

    @Schema(description = "待审核数")
    private Integer pending;

    @Schema(description = "已通过数")
    private Integer passed;

    @Schema(description = "未通过数")
    private Integer rejected;

    @Schema(description = "今日投递数")
    private Integer todayApply;

    @Schema(description = "各岗位投递分布")
    private List<PostDistribution> postDistribution;

    @Data
    @Schema(description = "岗位投递分布")
    public static class PostDistribution implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @Schema(description = "岗位ID")
        private Long postId;

        @Schema(description = "岗位名称")
        private String postName;

        @Schema(description = "投递数量")
        private Integer count;
    }
}

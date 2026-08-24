package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 课程章节 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MarketCourseChapterBo {

    /** 主键ID */
    private String id;

    /** 课程ID */
    @NotBlank(message = "课程ID不能为空")
    private String courseId;

    /** 章节标题 */
    @NotBlank(message = "章节标题不能为空")
    private String chapterTitle;

    /** 章节顺序 */
    private Integer chapterOrder;

    /** 课时数 */
    private Integer totalLessons;

    /** 总时长(分钟) */
    private Integer totalDuration;
}

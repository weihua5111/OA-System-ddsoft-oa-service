package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 课程章节 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MarketCourseChapterVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 课程ID */
    private String courseId;

    /** 章节标题 */
    private String chapterTitle;

    /** 章节顺序 */
    private Integer chapterOrder;

    /** 课时数 */
    private Integer totalLessons;

    /** 总时长(分钟) */
    private Integer totalDuration;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}

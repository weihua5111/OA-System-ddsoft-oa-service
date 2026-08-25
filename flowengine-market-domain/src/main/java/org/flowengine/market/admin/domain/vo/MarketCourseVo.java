package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 课程 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MarketCourseVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 课程标题 */
    private String title;

    /** 副标题 */
    private String subTitle;

    /** 封面图 */
    private String coverImage;

    /** 课程描述 */
    private String description;

    /** 讲师名称 */
    private String teacherName;

    /** 讲师头像 */
    private String teacherAvatar;

    /** 课程类型: 1-视频 2-图文 3-直播 */
    private String courseType;

    /** 总时长(分钟) */
    private Integer totalDuration;

    /** 总学员数 */
    private Integer totalStudents;

    /** 总章节数 */
    private Integer totalChapters;

    /** 总课时数 */
    private Integer totalLessons;

    /** 价格 */
    private BigDecimal price;

    /** 原价 */
    private BigDecimal originalPrice;

    /** 是否免费: 0-否 1-是 */
    private Integer isFree;

    /** 是否推荐: 0-否 1-是 */
    private Integer isRecommend;

    /** 是否热门: 0-否 1-是 */
    private Integer isHot;

    /** 状态: 0-下架 1-上架 */
    private Integer status;

    /** 模块ID */
    private String moduleId;

    /** 栏目ID */
    private String columnId;

    /** 分类ID */
    private String classId;

    /** 标签(逗号分隔) */
    private String tags;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}

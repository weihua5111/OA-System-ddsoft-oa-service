package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

import java.math.BigDecimal;

/**
 * 课程 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MarketCourseBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 课程标题 */
    @NotBlank(message = "课程标题不能为空")
    @Size(max = 200, message = "课程标题长度不能超过200个字符")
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
    @NotBlank(message = "课程类型不能为空")
    private String courseType;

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
}

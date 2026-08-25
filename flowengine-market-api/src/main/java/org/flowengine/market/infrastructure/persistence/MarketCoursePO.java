package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 课程信息PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_course")
public class MarketCoursePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 课程ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 课程名称 */
    private String courseName;

    /** 课程描述 */
    private String courseDesc;

    /** 课程封面 */
    private String coverImage;

    /** 讲师名称 */
    private String teacherName;

    /** 讲师头像 */
    private String teacherAvatar;

    /** 课程时长（分钟） */
    private Integer duration;

    /** 课程分类ID */
    private String categoryId;

    /** 栏目ID */
    private String columnId;

    /** 学习人数 */
    private Integer studentCount;

    /** 课程评分 */
    private BigDecimal rating;

    /** 课程状态 */
    private String status;

    /** 是否免费 */
    private Boolean isFree;

    /** 价格 */
    private BigDecimal price;

    /** 创建用户ID */
    private String createUser;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标记 */
    @TableLogic
    private Integer delFlag;
}

package org.flowengine.service.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 服务评价实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("service_review")
public class ServiceReview extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
    private Long id;

    /** 工单ID */
    private Long orderId;

    /** 工单编号 */
    private String orderNo;

    /** 评价用户ID */
    private Long userId;

    /** 评价用户名称 */
    private String userName;

    /** 客服用户ID */
    private Long serviceUserId;

    /** 客服用户名称 */
    private String serviceUserName;

    /** 综合评分 (1-非常不满意 2-不满意 3-一般 4-满意 5-非常满意) */
    private Integer rating;

    /** 服务态度评分 */
    private Integer attitudeRating;

    /** 服务质量评分 */
    private Integer qualityRating;

    /** 服务效率评分 */
    private Integer efficiencyRating;

    /** 评价内容 */
    private String content;

    /** 评价图片 (JSON数组) */
    private String images;

    /** 状态 (1-待评价 2-已评价 3-已追评) */
    private Integer status;

    /** 回复内容 */
    private String replyContent;

    /** 回复时间 */
    private LocalDateTime replyTime;

    /** 回复人ID */
    private Long replyUserId;

    /** 回复人名称 */
    private String replyUserName;

    /** 删除标志 (0-存在 1-删除) */
    private String delFlag;

    public static final int RATING_VERY_UNSATISFIED = 1;
    public static final int RATING_UNSATISFIED = 2;
    public static final int RATING_AVERAGE = 3;
    public static final int RATING_SATISFIED = 4;
    public static final int RATING_VERY_SATISFIED = 5;

    public static final int STATUS_PENDING = 1;
    public static final int STATUS_EVALUATED = 2;
    public static final int STATUS_REVIEWED = 3;
}

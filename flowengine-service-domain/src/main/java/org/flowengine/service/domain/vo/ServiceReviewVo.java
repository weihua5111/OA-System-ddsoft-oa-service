package org.flowengine.service.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.flowengine.service.domain.entity.ServiceReview;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 服务评价视图对象
 */
@Data
@AutoMapper(target = ServiceReview.class)
public class ServiceReviewVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 评价ID */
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

    /** 综合评分 */
    private Integer rating;

    /** 评分名称 */
    private String ratingName;

    /** 服务态度评分 */
    private Integer attitudeRating;

    /** 服务质量评分 */
    private Integer qualityRating;

    /** 服务效率评分 */
    private Integer efficiencyRating;

    /** 评价内容 */
    private String content;

    /** 评价图片列表 */
    private List<String> imageList;

    /** 状态 */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 回复内容 */
    private String replyContent;

    /** 回复时间 */
    private LocalDateTime replyTime;

    /** 回复人ID */
    private Long replyUserId;

    /** 回复人名称 */
    private String replyUserName;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;
}

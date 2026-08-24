package org.flowengine.service.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import org.flowengine.service.domain.entity.ServiceReview;

/**
 * 服务评价业务对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = ServiceReview.class, reverseConvertGenerate = false)
public class ServiceReviewBo extends BaseEntity {

    /** 评价ID */
    private Long id;

    /** 工单ID */
    @NotNull(message = "工单ID不能为空")
    private Long orderId;

    /** 综合评分 (1-5) */
    @NotNull(message = "评分不能为空")
    private Integer rating;

    /** 服务态度评分 */
    private Integer attitudeRating;

    /** 服务质量评分 */
    private Integer qualityRating;

    /** 服务效率评分 */
    private Integer efficiencyRating;

    /** 评价内容 */
    private String content;

    /** 评价图片 */
    private String images;

    /** 回复内容 */
    private String replyContent;
}

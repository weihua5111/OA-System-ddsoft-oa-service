package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务评价。
 * 20261007-chenweihua：一单可同时评价服务与受约人，用 target_type + target_id 区分，
 * 唯一约束保证同一单对同一对象只能评价一次——重复评价会让平均分被刷且无法追溯。
 *
 * <p>is_anonymous 为真时，前台展示与统计都要隐去评价人，
 * 所以评价人只落 evaluator_id 不落姓名，展示层按开关决定是否显示。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_order_review")
public class FeRsvOrderReview implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;
    private Long evaluatorId;

    /** service 评价服务 / provider 评价受约人 */
    private String targetType;

    private Long targetId;

    /** 总星级 1-5 */
    private Integer overallScore;

    /** 分项评分 JSON（响应/专业/态度等维度） */
    private String scores;

    /** 评价标签 JSON */
    private String tags;

    private String content;
    private String isAnonymous;

    /** 受约方回复 */
    private String replyContent;
    private Long replyBy;
    private LocalDateTime replyTime;

    /** visible 展示 / hidden 已隐藏 */
    private String status;

    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}

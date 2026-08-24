package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 意见评分持久化对象 - 对应 fe_workflow_opinion_score 表
 */
@Data
@TableName("fe_workflow_opinion_score")
public class OpinionScorePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 意见ID */
    private String opinionId;

    /** 评分用户ID */
    private Long userId;

    /** 评分用户名称 */
    private String userName;

    /** 评分星级(1-5) */
    private Integer score;

    /** 评分类型: STAR-星级, LIKE-点赞 */
    private String scoreType;

    /** 评分时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}

package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 评论持久化对象 - 对应 oa_comment 表
 */
@Data
@TableName("fe_wf_comment")
public class CommentPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 评论ID */
    private String commentId;

    /** 主贴ID */
    private String pid;

    /** 排序数 */
    private Integer idx;

    /** 实例ID */
    private String instId;

    /** 步骤ID */
    private String stepId;

    /** 评论内容 */
    private String content;

    /** 登录名 */
    private String loginName;

    /** 用户名 */
    private String userName;

    /** 发布时间 */
    private LocalDateTime postTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 意见类型: approve-同意, reject-驳回, delegate-委托, transfer-转派 */
    private String opinionType;

    /** 意见评分: 1-5分 */
    private Integer score;
}

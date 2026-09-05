package org.flowengine.workflow.domain.model.instance;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程评论领域模型
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 职责：表示流程实例中的评论信息
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkflowComment {

    /** 主键 */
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

    /** 是否为主评论 */
    public boolean isMainComment() {
        return pid == null || pid.isEmpty();
    }

    /** 是否已删除 */
    public boolean isDeleted() {
        return delFlag != null && delFlag == 1;
    }
}
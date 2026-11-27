package org.flowengine.answer.domain.repository;

import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaInvite;

/**
 * 邀请回答仓储接口。
 * 20261126-chenweihua：实现在 infrastructure.repository.impl（Task 4）。
 * (question_id, invitee_id) 局部唯一防重复邀请；被邀请人回答后 markAnswered 流转状态。
 */
public interface InviteRepository {

    /** 原子幂等插入（ON CONFLICT DO NOTHING）：true=本次插入成功，false=已邀过（并发/重试） */
    boolean insertIfAbsent(QaInvite i);

    boolean exists(Long questionId, Long inviteeId);

    /** 置 status='answered'（被邀请人在该问题下发布回答后调用） */
    int markAnswered(Long questionId, Long inviteeId);

    /** 我收到的邀请分页 */
    PageResult<QaInvite> pageByInvitee(Long inviteeId, int pageNum, int pageSize);

    /** 问题删除级联软删其全部邀请 */
    int softDeleteByQuestionId(Long questionId);
}

package org.flowengine.answer.domain.entity;

import lombok.Data;
import org.flowengine.answer.domain.enums.BountyStatus;
import org.flowengine.answer.domain.enums.QuestionStatus;
import org.flowengine.common.core.exception.ServiceException;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 问答问题聚合根。
 * 20261126-chenweihua：纯 POJO（禁 MyBatis 注解），字段与 qa_question 迁移列一一对应；
 * attachments 为 String 存 JSON 数组（Task 1 迁移列 text），领域层不解析。
 *
 * <p>领域规则（设计书 §4.2）：采纳仅提问者、closed 禁回答、
 * 悬赏状态机 none→active→settled/refunded 单向（一题一悬赏）。
 * 积分冻结/结算/退还的编排属应用层，本类只守卫状态与权限。
 */
@Data
public class QaQuestion implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String title;

    /** 富文本 HTML 原文 */
    private String content;

    /** 去标签纯文本，供 ILIKE / pg_trgm 检索 */
    private String contentText;

    private Long categoryId;

    private Long authorId;

    /** open/resolved/closed，见 {@link QuestionStatus} */
    private String status;

    private Integer viewCount;

    private Integer answerCount;

    private Integer likeCount;

    private Integer collectCount;

    private Integer bountyPoints;

    /** none/active/settled/refunded，见 {@link BountyStatus} */
    private String bountyStatus;

    private LocalDateTime bountyDeadline;

    private Long acceptedAnswerId;

    /** 置顶标记 char(1)：0 否 / 1 是 */
    private String isTop;

    /** 附件 JSON 数组字符串（text 列原样存取） */
    private String attachments;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /** 采纳权限：仅提问者本人（管理员也不可代采纳，积分归属问题作者） */
    public void assertAcceptableBy(Long userId) {
        if (authorId == null || !authorId.equals(userId)) {
            throw new ServiceException("仅提问者可采纳答案");
        }
    }

    /** closed 为终态，关闭后禁止新回答（已有内容保留可读） */
    public void assertAnswerable() {
        if (QuestionStatus.CLOSED.getCode().equals(status)) {
            throw new ServiceException("问题已关闭，禁止回答");
        }
    }

    /** 编辑权限：作者本人；管理员可治理编辑（设计书 §4.2 编辑/删除权限） */
    public void assertEditableBy(Long userId, boolean isAdmin) {
        if (isAdmin) {
            return;
        }
        if (authorId == null || !authorId.equals(userId)) {
            throw new ServiceException("仅提问者可编辑该问题");
        }
    }

    /**
     * 设置悬赏：仅 none 可进入 active，一题一悬赏（settled/refunded 后不可再设）。
     * 积分冻结由应用层在本方法通过后编排。
     */
    public void startBounty(int points, LocalDateTime deadline) {
        if (!BountyStatus.NONE.getCode().equals(bountyStatus)) {
            throw new ServiceException("该问题已设置过悬赏");
        }
        if (points <= 0) {
            throw new ServiceException("悬赏积分必须大于0");
        }
        this.bountyPoints = points;
        this.bountyDeadline = deadline;
        this.bountyStatus = BountyStatus.ACTIVE.getCode();
    }

    /** 结算：仅 active→settled，单向不可逆 */
    public void markBountySettled() {
        if (!BountyStatus.ACTIVE.getCode().equals(bountyStatus)) {
            throw new ServiceException("仅进行中的悬赏可结算");
        }
        this.bountyStatus = BountyStatus.SETTLED.getCode();
    }

    /** 退还：仅 active→refunded，单向不可逆（到期未采纳） */
    public void markBountyRefunded() {
        if (!BountyStatus.ACTIVE.getCode().equals(bountyStatus)) {
            throw new ServiceException("仅进行中的悬赏可退还");
        }
        this.bountyStatus = BountyStatus.REFUNDED.getCode();
    }

    /** 采纳/更换采纳：置被采纳回答并流转为已解决（积分转移由应用层编排） */
    public void changeAccepted(Long answerId) {
        this.acceptedAnswerId = answerId;
        this.status = QuestionStatus.RESOLVED.getCode();
    }

    /** 关闭问题：终态，只读 */
    public void close() {
        this.status = QuestionStatus.CLOSED.getCode();
    }
}

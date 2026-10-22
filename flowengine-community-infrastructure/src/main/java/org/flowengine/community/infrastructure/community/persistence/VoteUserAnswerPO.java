package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 投票用户答案PO - 对应表 vote_user_answer
 */
@TableName("vote_user_answer")
public class VoteUserAnswerPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 投票ID */
    private String voteId;

    /** 投票选项ID */
    private String voteListId;

    /** 用户ID */
    private String userId;

    /** 用户名 */
    private String userName;

    /** 答题时间 */
    private LocalDateTime answerDate;

    /** 租户编码 */
    private String tenantCode;

    /** 删除标志：0正常 1已删除 */
    @TableLogic
    private String delFlag;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getVoteId() {
        return voteId;
    }

    public void setVoteId(String voteId) {
        this.voteId = voteId;
    }

    public String getVoteListId() {
        return voteListId;
    }

    public void setVoteListId(String voteListId) {
        this.voteListId = voteListId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public LocalDateTime getAnswerDate() {
        return answerDate;
    }

    public void setAnswerDate(LocalDateTime answerDate) {
        this.answerDate = answerDate;
    }

    public String getTenantCode() {
        return tenantCode;
    }

    public void setTenantCode(String tenantCode) {
        this.tenantCode = tenantCode;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}

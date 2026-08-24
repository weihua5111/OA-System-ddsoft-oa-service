package org.flowengine.infrastructure.vote.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 20260417-用户投票答案持久化对象
 * 对应数据库表 sys_vote_user_answer
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_vote_user_answer")
public class VoteUserAnswerPO extends BaseDO {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 投票选项ID */
    private Long parentId;

    /** 用户ID */
    private Long userId;

    /** 用户选择的答案 */
    private String answer;
}

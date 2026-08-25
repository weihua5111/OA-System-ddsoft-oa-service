package org.flowengine.infrastructure.vote.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 20260417-投票用户权限持久化对象
 * 对应数据库表 sys_vote_user
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_vote_user")
public class VoteUserPO extends BaseDO {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 投票ID */
    private Long parentId;

    /** 用户ID */
    private Long userId;
}

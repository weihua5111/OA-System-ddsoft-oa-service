package org.flowengine.market.application.common.vo;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ????VO
 */
public record ForumReplyVO(
    String id,
    String postId,
    String content,
    String userId,
    String userName,
    String avatar,
    Integer likeCount,
    LocalDateTime createTime,
    LocalDateTime updateTime) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}

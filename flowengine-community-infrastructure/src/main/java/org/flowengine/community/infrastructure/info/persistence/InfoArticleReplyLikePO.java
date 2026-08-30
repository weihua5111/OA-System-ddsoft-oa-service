package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.community.infrastructure.community.persistence.CommunityBasePO;
import lombok.Getter;
import lombok.Setter;

/**
 * 信息回复点赞表（对齐旧系统回复点赞功能）
 * <p>
 * 幂等保护：同一用户对同一回复仅一条记录（唯一索引 uk_reply_like）。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_article_reply_like")
public class InfoArticleReplyLikePO extends CommunityBasePO {

    /** 回复ID */
    private Long replyId;

    /** 点赞用户ID */
    private String userId;

    /** 点赞用户名 */
    private String userName;
}

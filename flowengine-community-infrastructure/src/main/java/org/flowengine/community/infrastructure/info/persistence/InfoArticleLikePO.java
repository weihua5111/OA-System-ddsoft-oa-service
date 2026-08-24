package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.community.infrastructure.community.persistence.CommunityBasePO;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 信息文章点赞表（对齐旧表 community_article_like）
 * <p>
 * 幂等保护：同一用户对同一文章仅一条记录（唯一索引 uk_info_article_like）。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_article_like")
public class InfoArticleLikePO extends CommunityBasePO {

    /** 文章ID */
    private String articleId;

    /** 点赞用户ID */
    private String userId;

    /** 点赞用户名 */
    private String userName;

    /** 点赞时间 */
    private LocalDateTime createTime;
}
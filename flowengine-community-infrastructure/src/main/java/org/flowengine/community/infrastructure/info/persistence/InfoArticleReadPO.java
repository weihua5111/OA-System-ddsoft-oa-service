package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.community.infrastructure.community.persistence.CommunityBasePO;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 信息文章阅读记录表（对齐旧表 community_article_read）
 * <p>
 * 用于"阅读去重 + 阅读人统计"，与 info_article.read_count 冗余计数配合。
 * 同一用户阅读同一文章仅记一次（唯一索引 uk_info_article_read，防刷阅读数）。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_article_read")
public class InfoArticleReadPO extends CommunityBasePO {

    /** 文章ID */
    private String articleId;

    /** 阅读用户ID */
    private String userId;

    /** 阅读时间 */
    private LocalDateTime readTime;
}
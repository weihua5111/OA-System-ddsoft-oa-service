package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 信息文章阅读记录表（对齐旧表 community_article_read）
 * <p>
 * 用于"阅读去重 + 阅读人统计"，与 info_article.read_count 冗余计数配合。
 * 同一用户阅读同一文章仅记一次（唯一索引 uk_info_article_read，防刷阅读数）。
 * <p>
 * 不继承 CommunityBasePO：本表只有 id / article_id / user_id / read_time，
 * 没有 create_time、create_by、update_by、update_time、del_flag（口径同 InfoArticleLikePO）；
 * 阅读发生时间一律用 read_time，不再冗余一个同值的 create_time。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_article_read")
public class InfoArticleReadPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 文章ID */
    private String articleId;

    /** 阅读用户ID */
    private String userId;

    /** 阅读时间 */
    private LocalDateTime readTime;
}

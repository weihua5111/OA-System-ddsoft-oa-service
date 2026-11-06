package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 信息文章收藏表（对齐旧表 community_article_collection）
 * <p>
 * 幂等保护：同一用户对同一文章仅一条记录（唯一索引 uk_info_article_collection）。
 * <p>
 * 不继承 CommunityBasePO：本表只有 id / article_id / user_id / user_name / create_time，
 * 没有 create_by、update_by、update_time、del_flag（口径同 InfoArticleLikePO）。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_article_collection")
public class InfoArticleCollectionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 文章ID */
    private String articleId;

    /** 收藏用户ID */
    private String userId;

    /** 收藏用户名 */
    private String userName;

    /** 收藏时间 */
    private LocalDateTime createTime;
}

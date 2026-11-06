package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 信息文章点赞表（对齐旧表 community_article_like）
 * <p>
 * 幂等保护：同一用户对同一文章仅一条记录（唯一索引 uk_info_article_like）。
 * <p>
 * 不继承 CommunityBasePO：本表只有 id / article_id / user_id / user_name / create_time，
 * 没有 create_by、update_by、update_time、del_flag。基类的 @TableLogic 会让所有查询自动拼
 * WHERE del_flag = '0'、插入时又带上这几列，直接报「column does not exist」，
 * 线上表现为点赞链路与 GET /fe/info-c/article/detail/{id} 500。
 * 取消点赞因此走物理删除，唯一索引不再需要部分索引条件。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_article_like")
public class InfoArticleLikePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 文章ID */
    private String articleId;

    /** 点赞用户ID */
    private String userId;

    /** 点赞用户名 */
    private String userName;

    /** 点赞时间 */
    private LocalDateTime createTime;
}

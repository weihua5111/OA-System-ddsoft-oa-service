package org.flowengine.wiki.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.wiki.infrastructure.persistence.WikiFavoritePO;

/**
 * 20261127-chenweihua
 * 收藏 Mapper。
 * insertIgnore 走 PostgreSQL ON CONFLICT DO NOTHING：并发重复收藏在单语句内原子幂等，
 * 避免「先查后插」撞唯一索引导致事务进入 aborted 状态（接口 500）。
 */
@Mapper
public interface WikiFavoriteMapper extends BaseMapper<WikiFavoritePO> {

    @Insert("INSERT INTO fe_wiki_favorite (id, user_id, article_id, del_flag, create_by, create_time) "
            + "VALUES (#{id}, #{userId}, #{articleId}, #{delFlag}, #{createBy}, #{createTime}) "
            + "ON CONFLICT DO NOTHING")
    int insertIgnore(WikiFavoritePO po);
}

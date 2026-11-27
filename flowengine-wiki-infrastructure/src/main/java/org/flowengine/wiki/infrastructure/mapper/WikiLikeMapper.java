package org.flowengine.wiki.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.wiki.infrastructure.persistence.WikiLikePO;

/**
 * 20261127-chenweihua
 * 点赞 Mapper。insertIgnore 同收藏：ON CONFLICT DO NOTHING 原子幂等。
 */
@Mapper
public interface WikiLikeMapper extends BaseMapper<WikiLikePO> {

    @Insert("INSERT INTO fe_wiki_like (id, user_id, article_id, del_flag, create_by, create_time) "
            + "VALUES (#{id}, #{userId}, #{articleId}, #{delFlag}, #{createBy}, #{createTime}) "
            + "ON CONFLICT DO NOTHING")
    int insertIgnore(WikiLikePO po);
}

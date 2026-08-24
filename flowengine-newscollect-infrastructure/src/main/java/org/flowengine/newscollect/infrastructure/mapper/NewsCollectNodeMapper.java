package org.flowengine.newscollect.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.newscollect.infrastructure.persistence.NewsCollectNodePO;

import java.util.List;

/**
 * NewsCollectNode mapper interface
 */
@Mapper
public interface NewsCollectNodeMapper extends BaseMapper<NewsCollectNodePO> {

    /**
     * Find children by parent ID
     */
    @Select("SELECT id, parent_id, news_collect_id, sort, dir_name, create_time, update_time, " +
            "content_type, news_id, delete_flag " +
            "FROM fe_news_collect_node WHERE delete_flag = 0 AND parent_id = #{parentId} " +
            "ORDER BY sort ASC, create_time DESC")
    List<NewsCollectNodePO> selectByParentId(@Param("parentId") Long parentId);

    /**
     * Find all nodes by collection ID
     */
    @Select("SELECT id, parent_id, news_collect_id, sort, dir_name, create_time, update_time, " +
            "content_type, news_id, delete_flag " +
            "FROM fe_news_collect_node WHERE delete_flag = 0 AND news_collect_id = #{newsCollectId} " +
            "ORDER BY sort ASC, create_time DESC")
    List<NewsCollectNodePO> selectByNewsCollectId(@Param("newsCollectId") Long newsCollectId);

    /**
     * Find root nodes of a collection
     */
    @Select("SELECT id, parent_id, news_collect_id, sort, dir_name, create_time, update_time, " +
            "content_type, news_id, delete_flag " +
            "FROM fe_news_collect_node WHERE delete_flag = 0 AND news_collect_id = #{newsCollectId} " +
            "AND parent_id = 0 ORDER BY sort ASC, create_time DESC")
    List<NewsCollectNodePO> selectRootNodes(@Param("newsCollectId") Long newsCollectId);

    /**
     * Count children of a node
     */
    @Select("SELECT COUNT(*) FROM fe_news_collect_node WHERE delete_flag = 0 AND parent_id = #{parentId}")
    long countChildren(@Param("parentId") Long parentId);

    /**
     * Logical delete by ID
     */
    @Update("UPDATE fe_news_collect_node SET delete_flag = 1 WHERE id = #{id}")
    void logicalDeleteById(@Param("id") Long id);

    /**
     * Update sort order
     */
    @Update("UPDATE fe_news_collect_node SET sort = #{sort} WHERE id = #{id}")
    void updateSort(@Param("id") Long id, @Param("sort") Integer sort);

    /**
     * Update parent ID (for tree structure changes)
     */
    @Update("UPDATE fe_news_collect_node SET parent_id = #{parentId}, sort = #{sort}, update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    void updateParentAndSort(@Param("id") Long id, @Param("parentId") Long parentId, @Param("sort") Integer sort);
}

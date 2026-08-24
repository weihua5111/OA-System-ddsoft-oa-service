package org.flowengine.newscollect.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.newscollect.infrastructure.persistence.NewsCollectPO;

/**
 * NewsCollect mapper interface
 */
@Mapper
public interface NewsCollectMapper extends BaseMapper<NewsCollectPO> {

    /**
     * Paginate news collects with conditions
     */
    IPage<NewsCollectPO> selectPageByCondition(Page<NewsCollectPO> page,
                                               @Param("name") String name,
                                               @Param("columnDictId") String columnDictId);

    /**
     * Find all root collections
     */
    @Select("SELECT id, name, column_dict_id, type_dict_id, column_dict_name, type_dict_name, " +
            "cover_img, sort, tag_dict_id, create_by, create_time, update_by, update_time, " +
            "delete_flag, name_colour, font_size, display, description " +
            "FROM fe_news_collect WHERE delete_flag = 0 ORDER BY sort ASC, create_time DESC")
    java.util.List<NewsCollectPO> selectAllRoot();

    /**
     * Count all non-deleted records
     */
    @Select("SELECT COUNT(*) FROM fe_news_collect WHERE delete_flag = 0")
    long countAll();

    /**
     * Logical delete by ID
     */
    @Update("UPDATE fe_news_collect SET delete_flag = 1 WHERE id = #{id}")
    void logicalDeleteById(@Param("id") Long id);

    /**
     * Update sort order
     */
    @Update("UPDATE fe_news_collect SET sort = #{sort} WHERE id = #{id}")
    void updateSort(@Param("id") Long id, @Param("sort") Integer sort);

    /**
     * Update display status
     */
    @Update("UPDATE fe_news_collect SET display = #{display} WHERE id = #{id}")
    void updateDisplay(@Param("id") Long id, @Param("display") Integer display);
}

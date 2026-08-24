package org.flowengine.newscollect.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.newscollect.infrastructure.persistence.NewsSolutionThemePO;

/**
 * NewsSolutionTheme mapper interface
 */
@Mapper
public interface NewsSolutionThemeMapper extends BaseMapper<NewsSolutionThemePO> {

    /**
     * Paginate themes with conditions
     */
    IPage<NewsSolutionThemePO> selectPageByCondition(Page<NewsSolutionThemePO> page,
                                                     @Param("title") String title,
                                                     @Param("columnDictId") String columnDictId);

    /**
     * Find all non-deleted themes
     */
    @Select("SELECT id, title, introduction, banner, column_dict_id, create_time, update_time " +
            "FROM fe_news_solution_theme WHERE delete_flag = 0 ORDER BY create_time DESC")
    java.util.List<NewsSolutionThemePO> selectAll();

    /**
     * Find by column dictionary ID
     */
    @Select("SELECT id, title, introduction, banner, column_dict_id, create_time, update_time " +
            "FROM fe_news_solution_theme WHERE delete_flag = 0 AND column_dict_id = #{columnDictId} " +
            "ORDER BY create_time DESC")
    java.util.List<NewsSolutionThemePO> selectByColumnDictId(@Param("columnDictId") String columnDictId);

    /**
     * Count all non-deleted records
     */
    @Select("SELECT COUNT(*) FROM fe_news_solution_theme WHERE delete_flag = 0")
    long countAll();

    /**
     * Logical delete by ID
     */
    @Update("UPDATE fe_news_solution_theme SET delete_flag = 1 WHERE id = #{id}")
    void logicalDeleteById(@Param("id") Long id);
}

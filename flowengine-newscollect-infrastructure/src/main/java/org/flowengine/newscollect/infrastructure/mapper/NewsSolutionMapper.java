package org.flowengine.newscollect.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.newscollect.infrastructure.persistence.NewsSolutionPO;

import java.util.List;

/**
 * NewsSolution mapper interface
 */
@Mapper
public interface NewsSolutionMapper extends BaseMapper<NewsSolutionPO> {

    /**
     * Paginate solutions with conditions
     */
    IPage<NewsSolutionPO> selectPageByCondition(Page<NewsSolutionPO> page,
                                                @Param("title") String title,
                                                @Param("columnDictId") String columnDictId);

    /**
     * Find all non-deleted solutions
     */
    @Select("SELECT id, title, is_top, is_stat, column_dict_id, type_dict_id, back_img, " +
            "cover_img, top_img, introduction, delete_flag, create_time, update_time " +
            "FROM fe_news_solution WHERE delete_flag = 0 ORDER BY is_top DESC, create_time DESC")
    List<NewsSolutionPO> selectAll();

    /**
     * Find top/featured solutions
     */
    @Select("SELECT id, title, is_top, is_stat, column_dict_id, type_dict_id, back_img, " +
            "cover_img, top_img, introduction, delete_flag, create_time, update_time " +
            "FROM fe_news_solution WHERE delete_flag = 0 AND is_top = 1 ORDER BY create_time DESC")
    List<NewsSolutionPO> selectTopSolutions();

    /**
     * Find by column dictionary ID
     */
    @Select("SELECT id, title, is_top, is_stat, column_dict_id, type_dict_id, back_img, " +
            "cover_img, top_img, introduction, delete_flag, create_time, update_time " +
            "FROM fe_news_solution WHERE delete_flag = 0 AND column_dict_id = #{columnDictId} " +
            "ORDER BY is_top DESC, create_time DESC")
    List<NewsSolutionPO> selectByColumnDictId(@Param("columnDictId") String columnDictId);

    /**
     * Count all non-deleted records
     */
    @Select("SELECT COUNT(*) FROM fe_news_solution WHERE delete_flag = 0")
    long countAll();

    /**
     * Logical delete by ID
     */
    @Update("UPDATE fe_news_solution SET delete_flag = 1 WHERE id = #{id}")
    void logicalDeleteById(@Param("id") Long id);

    /**
     * Update top status
     */
    @Update("UPDATE fe_news_solution SET is_top = #{isTop} WHERE id = #{id}")
    void updateTopStatus(@Param("id") Long id, @Param("isTop") Integer isTop);
}

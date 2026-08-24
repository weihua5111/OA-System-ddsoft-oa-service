package org.flowengine.newscollect.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.newscollect.infrastructure.persistence.NewsSolutionTabPO;

import java.util.List;

/**
 * NewsSolutionTab mapper interface
 */
@Mapper
public interface NewsSolutionTabMapper extends BaseMapper<NewsSolutionTabPO> {

    /**
     * Find tabs by solution ID
     */
    @Select("SELECT id, tab_name, news_list, news_collects, parent_id, news_solution_id, " +
            "delete_flag, sort FROM fe_news_solution_tab WHERE delete_flag = 0 " +
            "AND news_solution_id = #{newsSolutionId} ORDER BY sort ASC, create_time DESC")
    List<NewsSolutionTabPO> selectBySolutionId(@Param("newsSolutionId") Long newsSolutionId);

    /**
     * Find root tabs of a solution
     */
    @Select("SELECT id, tab_name, news_list, news_collects, parent_id, news_solution_id, " +
            "delete_flag, sort FROM fe_news_solution_tab WHERE delete_flag = 0 " +
            "AND news_solution_id = #{newsSolutionId} AND parent_id = 0 " +
            "ORDER BY sort ASC, create_time DESC")
    List<NewsSolutionTabPO> selectRootTabs(@Param("newsSolutionId") Long newsSolutionId);

    /**
     * Find child tabs by parent ID
     */
    @Select("SELECT id, tab_name, news_list, news_collects, parent_id, news_solution_id, " +
            "delete_flag, sort FROM fe_news_solution_tab WHERE delete_flag = 0 " +
            "AND parent_id = #{parentId} ORDER BY sort ASC")
    List<NewsSolutionTabPO> selectByParentId(@Param("parentId") Long parentId);

    /**
     * Logical delete by ID
     */
    @Update("UPDATE fe_news_solution_tab SET delete_flag = 1 WHERE id = #{id}")
    void logicalDeleteById(@Param("id") Long id);

    /**
     * Update sort order
     */
    @Update("UPDATE fe_news_solution_tab SET sort = #{sort} WHERE id = #{id}")
    void updateSort(@Param("id") Long id, @Param("sort") Integer sort);
}

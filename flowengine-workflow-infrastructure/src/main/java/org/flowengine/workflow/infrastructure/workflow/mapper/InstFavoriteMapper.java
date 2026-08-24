package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstFavoritePO;

/**
 * 流程实例收藏 Mapper
 */
@Mapper
public interface InstFavoriteMapper extends BaseMapper<InstFavoritePO> {

    /**
     * 检查是否已收藏
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_favorite WHERE user_id = #{userId} AND inst_id = #{instId}")
    int existsByUserAndInst(@Param("userId") String userId, @Param("instId") String instId);

    /**
     * 取消收藏
     */
    @Delete("DELETE FROM fe_wf_inst_favorite WHERE user_id = #{userId} AND inst_id = #{instId}")
    int deleteByUserAndInst(@Param("userId") String userId, @Param("instId") String instId);

    /**
     * 获取用户收藏数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_favorite WHERE user_id = #{userId}")
    int countByUser(@Param("userId") String userId);

    /**
     * 获取实例收藏数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_favorite WHERE inst_id = #{instId}")
    int countByInst(@Param("instId") String instId);

    /**
     * 分页查询用户收藏的流程实例ID列表
     */
    @Select("SELECT inst_id FROM fe_wf_inst_favorite WHERE user_id = #{userId} ORDER BY create_time DESC LIMIT #{limit} OFFSET #{offset}")
    java.util.List<String> selectInstIdsByUser(@Param("userId") String userId, @Param("limit") int limit, @Param("offset") int offset);
}

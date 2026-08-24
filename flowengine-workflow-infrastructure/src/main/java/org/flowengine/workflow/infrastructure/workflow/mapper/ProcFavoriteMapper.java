package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcFavoritePO;

@Mapper
public interface ProcFavoriteMapper extends BaseMapper<ProcFavoritePO> {

    @Select("SELECT COUNT(*) FROM fe_wf_proc_favorite WHERE user_id = #{userId} AND proc_key = #{procKey}")
    long countByUserAndProc(@Param("userId") String userId, @Param("procKey") String procKey);

    @Select("SELECT COUNT(*) FROM fe_wf_proc_favorite WHERE user_id = #{userId}")
    long countByUser(@Param("userId") String userId);

    /**
     * 查询用户收藏的流程Key列表
     */
    @Select("SELECT proc_key FROM fe_wf_proc_favorite WHERE user_id = #{userId} ORDER BY create_time DESC")
    java.util.List<String> selectProcKeysByUser(@Param("userId") String userId);

    /**
     * 物理删除：根据 procKey 删除所有收藏记录
     * 用于彻底删除（authenticDeleteModel）时级联清理
     */
    @Delete("DELETE FROM fe_wf_proc_favorite WHERE proc_key = #{procKey}")
    int deleteByProcKey(@Param("procKey") String procKey);
}

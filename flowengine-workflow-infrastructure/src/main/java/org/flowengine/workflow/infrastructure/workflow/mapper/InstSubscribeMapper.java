package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstSubscribePO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程实例订阅 Mapper - 对应 fe_wf_inst_subscribe 表
 */
@Mapper
public interface InstSubscribeMapper extends BaseMapper<InstSubscribePO> {

    /**
     * 检查是否已订阅
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_subscribe WHERE inst_id = #{instId} AND user_id = #{userId} AND del_flag = 0")
    int existsByUserAndInst(@Param("instId") String instId, @Param("userId") String userId);

    /**
     * 取消订阅
     */
    @Update("UPDATE fe_wf_inst_subscribe SET del_flag = 1, update_time = CURRENT_TIMESTAMP WHERE inst_id = #{instId} AND user_id = #{userId} AND del_flag = 0")
    int unsubscribe(@Param("instId") String instId, @Param("userId") String userId);

    /**
     * 获取用户的订阅数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_subscribe WHERE user_id = #{userId} AND del_flag = 0")
    int countByUser(@Param("userId") String userId);

    /**
     * 获取实例的订阅数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_subscribe WHERE inst_id = #{instId} AND del_flag = 0")
    int countByInst(@Param("instId") String instId);

    /**
     * 查询用户的订阅列表
     */
    @Select("SELECT * FROM fe_wf_inst_subscribe WHERE user_id = #{userId} AND del_flag = 0 ORDER BY create_time DESC LIMIT #{limit} OFFSET #{offset}")
    List<InstSubscribePO> selectByUserId(@Param("userId") String userId, @Param("offset") int offset, @Param("limit") int limit);

    /**
     * 查询实例的订阅者列表
     */
    @Select("SELECT * FROM fe_wf_inst_subscribe WHERE inst_id = #{instId} AND del_flag = 0 ORDER BY create_time DESC")
    List<InstSubscribePO> selectByInstId(@Param("instId") String instId);

    /**
     * 查询过期的订阅并删除
     */
    @Delete("DELETE FROM fe_wf_inst_subscribe WHERE expire_time < #{now} AND del_flag = 0")
    int deleteExpired(@Param("now") LocalDateTime now);

    /**
     * 更新订阅过期时间
     */
    @Update("UPDATE fe_wf_inst_subscribe SET expire_time = #{expireTime}, update_time = CURRENT_TIMESTAMP WHERE inst_id = #{instId} AND user_id = #{userId} AND del_flag = 0")
    int updateExpireTime(@Param("instId") String instId, @Param("userId") String userId, @Param("expireTime") LocalDateTime expireTime);
}

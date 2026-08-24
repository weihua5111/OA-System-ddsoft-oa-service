package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowCcPO;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程抄送Mapper接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface WorkflowCcMapper extends BaseMapper<WorkflowCcPO> {

    /**
     * 根据抄送ID查询
     */
    @Select("SELECT * FROM fe_wf_cc WHERE cc_id = #{ccId} AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1")
    WorkflowCcPO selectByCcId(@Param("ccId") String ccId);

    /**
     * 根据抄送ID查询（加锁）
     */
    @Select("SELECT * FROM fe_wf_cc WHERE cc_id = #{ccId} AND (del_flag = 0 OR del_flag IS NULL) FOR UPDATE")
    WorkflowCcPO selectByCcIdForUpdate(@Param("ccId") String ccId);

    /**
     * 根据抄送人ID查询抄送列表
     */
    @Select("SELECT * FROM fe_wf_cc WHERE cc_user_id = #{ccUserId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY cc_time DESC")
    List<WorkflowCcPO> selectByCcUserId(@Param("ccUserId") String ccUserId);

    /**
     * 根据流程实例ID查询抄送列表
     */
    @Select("SELECT * FROM fe_wf_cc WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY cc_time DESC")
    List<WorkflowCcPO> selectByInstId(@Param("instId") String instId);

    /**
     * 统计抄送人未读数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_cc WHERE cc_user_id = #{ccUserId} AND read_status = 0 AND (del_flag = 0 OR del_flag IS NULL)")
    long countUnreadByCcUserId(@Param("ccUserId") String ccUserId);

    /**
     * 统计抄送人总数
     */
    @Select("SELECT COUNT(*) FROM fe_wf_cc WHERE cc_user_id = #{ccUserId} AND (del_flag = 0 OR del_flag IS NULL)")
    long countTotalByCcUserId(@Param("ccUserId") String ccUserId);

    /**
     * 更新已读时间
     */
    @Update("UPDATE fe_wf_cc SET read_status = 1, read_time = #{readTime} WHERE cc_id = #{ccId} AND (del_flag = 0 OR del_flag IS NULL)")
    int updateReadTime(@Param("ccId") String ccId, @Param("readTime") LocalDateTime readTime);

    /**
     * 批量标记为已读
     */
    @Update("UPDATE fe_wf_cc SET read_status = 1, read_time = #{readTime} WHERE cc_user_id = #{ccUserId} AND read_status = 0 AND (del_flag = 0 OR del_flag IS NULL)")
    int batchMarkAsRead(@Param("ccUserId") String ccUserId, @Param("readTime") LocalDateTime readTime);

    /**
     * 根据流程实例ID和用户ID更新已读时间
     * 用于更新实例信息抄送已读时间等场景
     *
     * @param instId 实例ID
     * @param userId 用户ID
     * @param readTime 已读时间
     * @return 更新数量
     */
    @Update("UPDATE fe_wf_cc SET read_status = 1, read_time = #{readTime} " +
            "WHERE inst_id = #{instId} AND cc_user_id = #{userId} AND read_status = 0 AND (del_flag = 0 OR del_flag IS NULL)")
    int updateReadTimeByInstAndUser(@Param("instId") String instId,
                                     @Param("userId") String userId,
                                     @Param("readTime") LocalDateTime readTime);

    /**
     * 根据抄送人ID和已读状态查询
     */
    @Select("SELECT * FROM fe_wf_cc WHERE cc_user_id = #{ccUserId} AND read_status = #{readStatus} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY cc_time DESC")
    List<WorkflowCcPO> selectByCcUserIdAndReadStatus(@Param("ccUserId") String ccUserId, @Param("readStatus") Integer readStatus);

    /**
     * 标记所有抄送为已读
     */
    @Update("UPDATE fe_wf_cc SET read_status = 1, read_time = #{readTime} WHERE cc_user_id = #{ccUserId} AND read_status = 0 AND (del_flag = 0 OR del_flag IS NULL)")
    int updateAllToReadByCcUserId(@Param("ccUserId") String ccUserId, @Param("readTime") LocalDateTime readTime);

    /**
     * 根据抄送ID删除（逻辑删除）
     */
    @Update("UPDATE fe_wf_cc SET del_flag = 1 WHERE cc_id = #{ccId}")
    int deleteByCcId(@Param("ccId") String ccId);

    /**
     * 根据抄送人ID统计总数
     */
    @Select("SELECT COUNT(*) FROM fe_wf_cc WHERE cc_user_id = #{ccUserId} AND (del_flag = 0 OR del_flag IS NULL)")
    long countByCcUserId(@Param("ccUserId") String ccUserId);
}

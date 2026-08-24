package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskTeamWorkerPO;

import java.util.List;

/**
 * OA任务协作人Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskTeamWorkerMapper extends BaseMapper<OaTaskTeamWorkerPO> {

    /**
     * 查询任务协作人列表
     */
    List<OaTaskTeamWorkerPO> selectTaskWorkers(@Param("taskId") String taskId);

    /**
     * 查询用户参与的任务列表
     */
    List<String> selectUserTasks(@Param("userId") String userId, @Param("workerType") String workerType);

    /**
     * 检查是否已是协作人
     */
    int countByTaskAndUser(@Param("taskId") String taskId, @Param("userId") String userId);

    /**
     * 批量添加协作人
     */
    int batchInsertWorkers(@Param("list") List<OaTaskTeamWorkerPO> list);

    /**
     * 删除所有协作人
     */
    int deleteAllWorkers(@Param("taskId") String taskId);

    /**
     * 根据用户ID删除协作人
     */
    int deleteByTaskAndUser(@Param("taskId") String taskId, @Param("userId") String userId);
}

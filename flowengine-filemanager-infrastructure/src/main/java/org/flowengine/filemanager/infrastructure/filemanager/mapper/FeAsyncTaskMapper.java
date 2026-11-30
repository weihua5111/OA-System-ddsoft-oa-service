package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeAsyncTaskPO;

/**
 * 异步任务 Mapper
 */
@Mapper
public interface FeAsyncTaskMapper {

    /**
     * 根据任务ID查询
     */
    FeAsyncTaskPO selectByTaskId(@Param("taskId") String taskId);

    /**
     * 插入任务
     */
    int insert(FeAsyncTaskPO po);

    /**
     * 更新状态
     */
    int updateStatus(@Param("taskId") String taskId, @Param("status") String status);

    /**
     * 更新进度
     */
    int updateProgress(@Param("taskId") String taskId,
                        @Param("processedCount") Integer processedCount,
                        @Param("failedCount") Integer failedCount);

    /**
     * 更新错误信息
     */
    int updateErrorMsg(@Param("taskId") String taskId, @Param("errorMsg") String errorMsg);

    /**
     * 删除过期任务
     */
    int deleteExpired();

    /**
     */
    int deleteByTaskId(@Param("taskId") String taskId);
}

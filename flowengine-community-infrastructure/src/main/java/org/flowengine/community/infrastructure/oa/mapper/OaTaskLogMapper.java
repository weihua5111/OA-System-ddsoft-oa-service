package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskLogPO;

import java.util.List;

/**
 * OA任务日志Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskLogMapper extends BaseMapper<OaTaskLogPO> {

    /**
     * 分页查询任务日志
     */
    IPage<OaTaskLogPO> selectTaskLogPage(Page<?> page, @Param("taskId") String taskId);

    /**
     * 查询任务日志列表(不分页)
     */
    List<OaTaskLogPO> selectTaskLogList(@Param("taskId") String taskId);

    /**
     * 根据操作类型查询日志
     */
    List<OaTaskLogPO> selectLogsByActionType(@Param("taskId") String taskId, @Param("actionType") String actionType);

    /**
     * 查询用户操作日志
     */
    IPage<OaTaskLogPO> selectUserLogPage(Page<?> page, @Param("userId") String userId);

    /**
     * 统计任务操作次数
     */
    int countByActionType(@Param("taskId") String taskId, @Param("actionType") String actionType);
}

package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskFinishPO;

import java.util.List;

/**
 * OA任务完成历史Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskFinishMapper extends BaseMapper<OaTaskFinishPO> {

    /**
     * 分页查询任务完成历史
     */
    IPage<OaTaskFinishPO> selectTaskFinishPage(Page<?> page, @Param("taskId") String taskId);

    /**
     * 查询任务完成历史(不分页)
     */
    List<OaTaskFinishPO> selectTaskFinishList(@Param("taskId") String taskId);

    /**
     * 根据ID查询完成历史详情
     */
    OaTaskFinishPO selectFinishDetail(@Param("id") String id);

    /**
     * 查询用户完成历史
     */
    IPage<OaTaskFinishPO> selectUserFinishPage(Page<?> page, @Param("userId") String userId);

    /**
     * 查询待审批完成记录
     */
    IPage<OaTaskFinishPO> selectPendingAuditPage(Page<?> page);

    /**
     * 统计完成次数
     */
    int countFinishTimes(@Param("taskId") String taskId);

    /**
     * 查询最新完成记录
     */
    OaTaskFinishPO selectLatestFinish(@Param("taskId") String taskId);
}

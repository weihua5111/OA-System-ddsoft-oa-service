package org.flowengine.appbusiness.persistence.oaproject.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.appbusiness.persistence.oaproject.task.po.OaTaskReportPO;

import java.util.List;

/**
 * OA任务汇报Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskReportMapper extends BaseMapper<OaTaskReportPO> {

    /**
     * 分页查询任务汇报
     */
    IPage<OaTaskReportPO> selectReportPage(Page<OaTaskReportPO> page, @Param("taskId") Long taskId);

    /**
     * 根据任务ID查询汇报列表
     */
    List<OaTaskReportPO> selectByTaskId(@Param("taskId") Long taskId);

    /**
     * 根据汇报人ID查询汇报列表
     */
    List<OaTaskReportPO> selectByReporterId(@Param("reporterId") Long reporterId);

    /**
     * 统计任务的汇报数
     */
    Long countByTaskId(@Param("taskId") Long taskId);

    /**
     * 增加点赞数
     */
    int incrementLikeNum(@Param("id") Long id);
}

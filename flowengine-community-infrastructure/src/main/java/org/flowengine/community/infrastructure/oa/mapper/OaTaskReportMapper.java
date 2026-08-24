package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskReportPO;

import java.util.List;

/**
 * OA任务汇报Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskReportMapper extends BaseMapper<OaTaskReportPO> {

    /**
     * 分页查询任务汇报列表
     */
    IPage<OaTaskReportPO> selectTaskReportPage(Page<?> page, @Param("taskId") String taskId);

    /**
     * 查询任务汇报列表(不分页)
     */
    List<OaTaskReportPO> selectTaskReportList(@Param("taskId") String taskId);

    /**
     * 根据ID查询汇报详情
     */
    OaTaskReportPO selectReportDetail(@Param("id") String id);

    /**
     * 查询用户汇报列表
     */
    IPage<OaTaskReportPO> selectUserReportPage(Page<?> page, @Param("userId") String userId, 
                                              @Param("beginDate") java.time.LocalDateTime beginDate,
                                              @Param("endDate") java.time.LocalDateTime endDate);

    /**
     * 统计汇报数量
     */
    int countReports(@Param("taskId") String taskId);

    /**
     * 查询最新汇报
     */
    OaTaskReportPO selectLatestReport(@Param("taskId") String taskId);
}

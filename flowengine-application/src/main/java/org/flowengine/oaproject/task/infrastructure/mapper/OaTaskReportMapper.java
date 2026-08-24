package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.oaproject.task.infrastructure.persistence.OaTaskReportPO;

import java.util.List;

/**
 * OA任务汇报Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaTaskReportMapper extends BaseMapper<OaTaskReportPO> {

    List<OaTaskReportPO> selectByTaskId(@Param("taskId") Long taskId);

    List<OaTaskReportPO> selectByReporterId(@Param("reporterId") Long reporterId);

    IPage<OaTaskReportPO> selectReportPage(IPage<OaTaskReportPO> page, @Param("taskId") Long taskId);

    int incrementLikeNum(@Param("id") Long id);
}

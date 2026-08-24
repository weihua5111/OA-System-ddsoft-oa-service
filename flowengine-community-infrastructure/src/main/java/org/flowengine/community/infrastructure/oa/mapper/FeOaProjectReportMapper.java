package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectReportPO;

import java.util.List;

/**
 * OA项目报表Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeOaProjectReportMapper extends BaseMapper<FeOaProjectReportPO> {

    /**
     * 根据项目ID查询报表列表
     */
    List<FeOaProjectReportPO> selectByProjectId(@Param("projectId") String projectId);

    /**
     * 根据用户ID查询报表列表
     */
    List<FeOaProjectReportPO> selectByUserId(@Param("userId") String userId);

    /**
     * 查询待审核报表
     */
    List<FeOaProjectReportPO> selectPendingReports();

    /**
     * 更新报表状态
     */
    int updateReportStatus(@Param("id") String id, @Param("status") String status, @Param("updateBy") String updateBy);
}

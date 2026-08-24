package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectMilestonePO;

import java.time.LocalDate;
import java.util.List;

/**
 * OA项目里程碑Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeOaProjectMilestoneMapper extends BaseMapper<FeOaProjectMilestonePO> {

    /**
     * 根据项目ID查询里程碑列表
     */
    List<FeOaProjectMilestonePO> selectByProjectId(@Param("projectId") String projectId);

    /**
     * 根据ID查询里程碑详情
     */
    FeOaProjectMilestonePO selectMilestoneDetailById(@Param("id") String id);

    /**
     * 更新里程碑状态
     */
    int updateMilestoneStatus(@Param("id") String id,
                              @Param("status") String status,
                              @Param("progress") Integer progress,
                              @Param("actualDate") LocalDate actualDate);

    /**
     * 更新里程碑进度
     */
    int updateMilestoneProgress(@Param("id") String id, @Param("progress") Integer progress, @Param("updateBy") String updateBy);

    /**
     * 删除里程碑(软删除)
     */
    int deleteMilestone(@Param("id") String id);

    /**
     * 统计项目里程碑总数
     */
    int countByProjectId(@Param("projectId") String projectId);

    /**
     * 统计已完成里程碑数
     */
    int countCompletedByProjectId(@Param("projectId") String projectId);

    /**
     * 统计里程碑任务数量
     */
    int countTaskByMilestoneId(@Param("milestoneId") String milestoneId);

    /**
     * 统计里程碑已完成任务数量
     */
    int countCompletedTaskByMilestoneId(@Param("milestoneId") String milestoneId);

    /**
     * 更新里程碑收藏状态
     */
    int updateMilestoneFavorite(@Param("id") String id, @Param("favorites") String favorites, @Param("updateBy") String updateBy);

    /**
     * 分页查询里程碑列表
     */
    IPage<FeOaProjectMilestonePO> selectMilestonePage(Page<?> page,
                                                       @Param("keyword") String keyword,
                                                       @Param("projectId") String projectId,
                                                       @Param("status") String status);
}

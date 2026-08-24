package org.flowengine.appbusiness.persistence.oaproject.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.appbusiness.persistence.oaproject.project.po.ProjectStagePO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 项目阶段Mapper
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
@Repository
public interface ProjectStageMapper extends BaseMapper<ProjectStagePO> {

    /**
     * 查询项目阶段列表
     */
    List<ProjectStagePO> selectStageListByProjectId(@Param("projectId") Long projectId);

    /**
     * 查询阶段详情
     */
    ProjectStagePO selectStageById(@Param("id") Long id);

    /**
     * 查询最大排序号
     */
    Integer selectMaxSortByParentId(@Param("projectId") Long projectId, @Param("parentStageId") Long parentStageId);

    /**
     * 检查是否有关联数据
     */
    long existsRelated(@Param("id") Long id);

    /**
     * 插入阶段
     */
    int insertStage(@Param("stage") ProjectStagePO stage);

    /**
     * 更新阶段
     */
    int updateStage(@Param("stage") ProjectStagePO stage);

    /**
     * 删除阶段
     */
    int deleteStage(@Param("id") Long id);

    /**
     * 更新排序（删除前）
     */
    int updateSortBeforeDelete(@Param("projectId") Long projectId, @Param("parentStageId") Long parentStageId, @Param("sort") Integer sort);

    /**
     * 更新排序（拖拽前移）
     */
    int updateSortBefore(@Param("excludeId") Long excludeId, @Param("projectId") Long projectId, 
                         @Param("parentStageId") Long parentStageId, @Param("oldSort") int oldSort, @Param("newSort") int newSort);

    /**
     * 更新排序（拖拽后移）
     */
    int updateSortAfter(@Param("excludeId") Long excludeId, @Param("projectId") Long projectId, 
                        @Param("parentStageId") Long parentStageId, @Param("oldSort") int oldSort, @Param("newSort") int newSort);

    /**
     * 更新排序号
     */
    int updateSort(@Param("id") Long id, @Param("sort") Integer sort);
}

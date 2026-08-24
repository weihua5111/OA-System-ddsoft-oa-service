package org.flowengine.oaproject.domain.repository.oaproject;

import org.flowengine.domain.Repository;
import org.flowengine.oaproject.domain.model.oaproject.ProjectStage;

import java.util.List;

/**
 * 项目阶段仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface ProjectStageRepository extends Repository<ProjectStage, Long> {

    /**
     * 根据项目ID查询所有阶段（按顺序）
     */
    List<ProjectStage> findByProjectIdOrderByStageOrderAsc(Long projectId);

    /**
     * 根据项目ID和阶段序号查询
     */
    ProjectStage findByProjectIdAndStageOrder(Long projectId, Integer stageOrder);
}
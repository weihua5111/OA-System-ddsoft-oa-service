package org.flowengine.appbusiness.persistence.oaproject.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;
import org.flowengine.application.oaproject.project.dto.ProjectQueryDTO;
import org.flowengine.appbusiness.persistence.oaproject.project.po.ProjectPO;
import org.springframework.stereotype.Repository;

/**
 * 项目Mapper
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
@Repository
public interface ProjectMapper extends BaseMapper<ProjectPO> {

    /**
     * 分页查询项目列表
     * 
     * @param page 分页对象
     * @param query 查询条件
     * @return 分页结果
     */
    IPage<ProjectPO> selectProjectPage(Page<ProjectPO> page, @Param("query") ProjectQueryDTO query);

    /**
     * 查询项目详情
     */
    ProjectPO selectProjectById(@Param("id") Long id);

    /**
     * 统计各状态项目数量
     */
    java.util.List<ProjectPO> countByStatus();

    /**
     * 查询子项目列表
     */
    java.util.List<ProjectPO> selectSubProjectList(@Param("parentId") Long parentId);

    /**
     * 查询顶级项目列表
     */
    java.util.List<ProjectPO> selectTopLevelProjectList();

    /**
     * 查询祖先项目列表(向上追溯)
     */
    java.util.List<ProjectPO> selectAncestorProjectList(@Param("projectId") Long projectId);

    /**
     * 查询项目树
     */
    java.util.List<ProjectPO> selectProjectTree(@Param("projectId") Long projectId);

    /**
     * 根据日期范围查询项目
     */
    java.util.List<ProjectPO> selectProjectsByDateRange(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate);

    /**
     * 锁定项目
     */
    int lockProject(@Param("id") Long id);

    /**
     * 解锁项目
     */
    int unlockProject(@Param("id") Long id);

    /**
     * 更新项目状态
     */
    int updateProjectStatus(@Param("id") Long id, @Param("status") String status);

    /**
     * 检查项目名称是否存在
     */
    int existsByName(@Param("name") String name, @Param("excludeId") Long excludeId);

    /**
     * 批量插入
     */
    int insertBatch(@Param("list") java.util.List<ProjectPO> list);
}

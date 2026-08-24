package org.flowengine.domain.facade.oaproject;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.application.oaproject.project.dto.ProjectCreateDTO;
import org.flowengine.application.oaproject.project.dto.ProjectQueryDTO;
import org.flowengine.application.oaproject.project.dto.ProjectUpdateDTO;
import org.flowengine.application.oaproject.project.vo.ProjectStatsVO;
import org.flowengine.application.oaproject.project.vo.ProjectVO;

import java.util.List;

/**
 * OA项目 — 项目管理门面接口
 *
 * <p>定义 Controller 层（API 模块）可见的全部业务操作契约。
 * 实现类位于 flowengine-application 层，由 Spring 依赖注入生效。
 * API 层通过此接口依赖 Domain 层，Application 层实现此接口，依赖方向符合 DDD/Clean Architecture。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface ProjectFacade {

    // ==================== 项目 CRUD ====================

    /**
     * 分页查询项目列表（SQL 分页）
     *
     * @param query    查询条件
     * @param pageNo   页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    IPage<ProjectVO> queryProjectPage(ProjectQueryDTO query, int pageNo, int pageSize);

    /**
     * 查询项目详情
     *
     * @param id 项目ID
     * @return 项目视图对象
     */
    ProjectVO getProjectDetail(Long id);

    /**
     * 创建项目
     *
     * @param dto    创建参数
     * @param userId 操作用户ID
     * @return 创建后的项目视图对象
     */
    ProjectVO createProject(ProjectCreateDTO dto, Long userId);

    /**
     * 更新项目
     *
     * @param dto    更新参数
     * @param userId 操作用户ID
     * @return 更新后的项目视图对象
     */
    ProjectVO updateProject(ProjectUpdateDTO dto, Long userId);

    /**
     * 删除项目（软删除）
     *
     * @param id     项目ID
     * @param userId 操作用户ID
     */
    void deleteProject(Long id, Long userId);

    /**
     * 锁定项目
     *
     * @param id     项目ID
     * @param userId 操作用户ID
     */
    void lockProject(Long id, Long userId);

    /**
     * 解锁项目
     *
     * @param id     项目ID
     * @param userId 操作用户ID
     */
    void unlockProject(Long id, Long userId);

    // ==================== 项目统计与导航 ====================

    /**
     * 获取项目统计（各状态数量）
     *
     * @return 统计视图对象
     */
    ProjectStatsVO getProjectStats();

    /**
     * 创建子项目
     *
     * @param dto      创建参数
     * @param parentId 父项目ID
     * @param userId   操作用户ID
     * @return 子项目ID
     */
    Long createSubProject(ProjectCreateDTO dto, Long parentId, Long userId);

    /**
     * 移动项目（调整父子关系）
     *
     * @param projectId   项目ID
     * @param newParentId 新的父项目ID（null 表示提升为顶级）
     * @param userId      操作用户ID
     */
    void moveProject(Long projectId, Long newParentId, Long userId);

    /**
     * 获取子项目列表
     *
     * @param parentId 父项目ID
     * @return 子项目列表
     */
    List<ProjectVO> getSubProjectList(Long parentId);

    /**
     * 获取顶级项目列表
     *
     * @return 顶级项目列表
     */
    List<ProjectVO> getTopLevelProjectList();

    /**
     * 获取祖先项目列表（用于面包屑导航）
     *
     * @param projectId 项目ID
     * @return 按层级从根到父的祖先列表
     */
    List<ProjectVO> getAncestorProjectList(Long projectId);

    /**
     * 获取项目树
     *
     * @param projectId 项目ID
     * @return 项目及其所有子项目的扁平列表（可前端组装为树）
     */
    List<ProjectVO> getProjectTree(Long projectId);

    /**
     * 获取项目面包屑路径文字
     *
     * @param projectId 项目ID
     * @return 面包屑文字，格式：根项目 / 父项目 / 当前项目
     */
    String getProjectBreadcrumb(Long projectId);

    /**
     * 获取日期范围内的项目（用于日历视图）
     *
     * @param startDate 开始日期（yyyy-MM-dd）
     * @param endDate   结束日期（yyyy-MM-dd）
     * @return 项目列表
     */
    List<ProjectVO> getProjectsByDateRange(String startDate, String endDate);
}

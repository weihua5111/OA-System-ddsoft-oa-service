package org.flowengine.studio.application;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.application.dto.StudioPreviewBundle;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 项目应用服务（DDD Application 层）
 * <p>
 * 编排领域对象与仓储，提供项目级 CRUD 能力。
 *
 * @author chenweihua
 */
@RequiredArgsConstructor
@Service
public class StudioProjectApplicationService {

    private final StudioProjectRepository studioProjectRepository;
    /** 20260916-chenweihua: 新建项目时自动创建首个页面，避免出现"有项目但无页面"的空壳状态 */
    private final StudioPageApplicationService studioPageApplicationService;
    /** 20260918-chenweihua: 建项同时建默认画布，页面挂 canvas_id（文档 17 N1） */
    private final StudioCanvasApplicationService studioCanvasApplicationService;
    /** 20260918-chenweihua: 删项目级联删文件夹（文档 17 C9） */
    private final StudioFolderApplicationService studioFolderApplicationService;

    /** 新建项目时的默认画布尺寸，对齐 1440×900 的常见桌面稿纸比例 */
    private static final int DEFAULT_CANVAS_WIDTH = 1440;
    private static final int DEFAULT_CANVAS_HEIGHT = 900;
    /** 首屏默认页名称 */
    private static final String DEFAULT_PAGE_NAME = "页面 1";
    private static final String DEFAULT_CANVAS_NAME = "画布";

    /**
     * 分页查询项目列表
     *
     * @param pageNum     当前页码
     * @param pageSize    每页条数
     * @param projectName 项目名称（模糊匹配，可为空）
     * @param projectType 项目类型（可为空）
     * @param starred     是否收藏（可为空）
     */
    public IPage<StudioProject> selectPage(Integer pageNum, Integer pageSize,
                                           String projectName, String projectType, String starred) {
        Page<StudioProject> page = new Page<>(pageNum, pageSize);
        return studioProjectRepository.selectPage(page, projectName, projectType, starred);
    }

    /** 查询项目详情 */
    public StudioProject selectById(Long id) {
        StudioProject project = studioProjectRepository.selectById(id);
        if (project == null) {
            throw new ServiceException("项目不存在或已被删除");
        }
        return project;
    }

    /**
     * 预览冷路径一次拉齐：项目 + 全页 content + 画布 + 文件夹。
     * 20260923-chenweihua（P2-T29-02）
     */
    public StudioPreviewBundle loadPreviewBundle(Long projectId) {
        StudioProject project = selectById(projectId);
        StudioPreviewBundle bundle = new StudioPreviewBundle();
        bundle.setProject(project);
        bundle.setPages(studioPageApplicationService.selectListWithContentByProject(projectId));
        bundle.setCanvases(studioCanvasApplicationService.selectListByProject(projectId));
        bundle.setFolders(studioFolderApplicationService.selectListByProject(projectId));
        return bundle;
    }

    /**
     * 新建项目
     * <p>
     * 20260916-chenweihua: 建项目同时建首个空页面。原因是编辑器打开项目后必须立刻有页面可渲染，
     * 若让前端在打开时再补建，会出现"首次保存前页面不存在"的竞态。
     * <p>
     * 20260918-chenweihua: 先建默认画布，首页挂 canvasId（文档 17）。
     *
     * @return 新项目 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(StudioProject entity) {
        validate(entity);
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(entity.getCreateBy());
        entity.setUpdateTime(entity.getCreateTime());
        entity.setDelFlag("0");
        entity.setRevision(0);
        entity.setStatus(StringUtils.isBlank(entity.getStatus()) ? "0" : entity.getStatus());
        entity.setStarred(StringUtils.isBlank(entity.getStarred()) ? "0" : entity.getStarred());
        if (entity.getCanvasWidth() == null) {
            entity.setCanvasWidth(DEFAULT_CANVAS_WIDTH);
        }
        if (entity.getCanvasHeight() == null) {
            entity.setCanvasHeight(DEFAULT_CANVAS_HEIGHT);
        }
        studioProjectRepository.insert(entity);

        StudioCanvas firstCanvas = new StudioCanvas()
                .setProjectId(entity.getId())
                .setCanvasName(DEFAULT_CANVAS_NAME)
                .setSortOrder(0)
                .setWidth(entity.getCanvasWidth())
                .setHeight(entity.getCanvasHeight());
        Long canvasId = studioCanvasApplicationService.insert(firstCanvas);

        StudioPage firstPage = new StudioPage()
                .setProjectId(entity.getId())
                .setCanvasId(canvasId)
                .setPageName(DEFAULT_PAGE_NAME)
                .setSortOrder(1)
                .setWidth(entity.getCanvasWidth())
                .setHeight(entity.getCanvasHeight());
        studioPageApplicationService.insert(firstPage);

        return entity.getId();
    }

    /**
     * 更新项目
     * <p>
     * 20260916-chenweihua: 走乐观锁。项目元信息可能被两个入口同时改
     * （编辑器内的重命名 / 列表页的收藏），无版本校验会互相覆盖。
     * <p>
     * 与页面保存同理，必须把新 revision 回给调用方：连续两次重命名时，
     * 第二次若仍带旧版本号会被判为冲突，用户看到的是「保存失败」而非自己的操作结果。
     *
     * @return 更新后的新 revision
     */
    @Transactional(rollbackFor = Exception.class)
    public int update(StudioProject entity) {
        if (entity.getId() == null) {
            throw new ServiceException("项目ID不能为空");
        }
        if (entity.getRevision() == null) {
            throw new ServiceException("缺少版本号，无法保存");
        }
        if (StringUtils.isNotBlank(entity.getProjectName()) && entity.getProjectName().length() > 200) {
            throw new ServiceException("项目名称不能超过 200 个字符");
        }
        entity.setUpdateBy(LoginHelper.getUserIdStr());
        int rows = studioProjectRepository.updateWithRevision(entity);
        if (rows == 0) {
            throw new ServiceException("该项目已被其他会话修改，请刷新后重试");
        }
        // 仓储实现固定按 +1 递增，与页面保存保持一致
        return entity.getRevision() + 1;
    }

    /**
     * 切换收藏状态
     * <p>
     * 20260916-chenweihua: 收藏不参与乐观锁（见仓储实现注释），
     * 否则用户在编辑器里保存内容时点收藏会报"已被其他会话修改"。
     */
    @Transactional(rollbackFor = Exception.class)
    public void toggleStarred(Long id, String starred) {
        if (id == null) {
            throw new ServiceException("项目ID不能为空");
        }
        if (!"0".equals(starred) && !"1".equals(starred)) {
            throw new ServiceException("收藏状态取值非法");
        }
        int rows = studioProjectRepository.updateStarred(id, starred, LoginHelper.getUserIdStr());
        if (rows == 0) {
            throw new ServiceException("项目不存在或已被删除");
        }
    }

    /** 统计项目下的页面数（列表页展示用） */
    public long countPages(Long projectId) {
        return studioProjectRepository.countPages(projectId);
    }

    /**
     * 批量删除项目
     * <p>
     * 20260916-chenweihua: 级联逻辑删除项目下的全部页面。
     * 只删项目不删页面会留下大量孤儿页面数据，且这些页面的 content 快照可能很大，
     * 长期累积会显著膨胀数据库。
     * <p>
     * 20260918-chenweihua: 同步级联删画布与文件夹（文档 17 C9）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的项目");
        }
        for (Long id : ids) {
            studioPageApplicationService.deleteByProjectId(id);
            studioCanvasApplicationService.deleteByProjectId(id);
            studioFolderApplicationService.deleteByProjectId(id);
        }
        studioProjectRepository.deleteByIds(ids);
    }

    /** 参数校验 */
    private void validate(StudioProject entity) {
        if (StringUtils.isBlank(entity.getProjectName())) {
            throw new ServiceException("项目名称不能为空");
        }
        if (entity.getProjectName().length() > 200) {
            throw new ServiceException("项目名称不能超过 200 个字符");
        }
        if (StringUtils.isBlank(entity.getProjectType())) {
            throw new ServiceException("项目类型不能为空");
        }
        if (!"design".equals(entity.getProjectType())
                && !"proto".equals(entity.getProjectType())
                && !"whiteboard".equals(entity.getProjectType())) {
            throw new ServiceException("项目类型只能是 design / proto / whiteboard");
        }
    }
}

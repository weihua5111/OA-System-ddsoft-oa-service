package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import org.flowengine.studio.domain.model.entity.StudioFolder;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioFolderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Studio 画布应用服务（文档 17 N1）
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class StudioCanvasApplicationService {

    private final StudioCanvasRepository studioCanvasRepository;
    private final StudioFolderRepository studioFolderRepository;

    private static final int DEFAULT_WIDTH = 1440;
    private static final int DEFAULT_HEIGHT = 900;
    private static final String DEFAULT_NAME = "画布";

    public List<StudioCanvas> selectListByProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        return studioCanvasRepository.selectListByProject(projectId);
    }

    /** 回收站列表（文档 17 N3 C8） */
    public List<StudioCanvas> selectTrashByProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        return studioCanvasRepository.selectTrashByProject(projectId);
    }

    public StudioCanvas selectById(Long id) {
        StudioCanvas canvas = studioCanvasRepository.selectById(id);
        if (canvas == null || canvas.getDeletedAt() != null) {
            throw new ServiceException("画布不存在或已在回收站");
        }
        return canvas;
    }

    /**
     * 新建画布。sortOrder 未传时服务端取 max+1。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(StudioCanvas entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        if (StringUtils.isBlank(entity.getCanvasName())) {
            entity.setCanvasName(DEFAULT_NAME);
        }
        if (entity.getCanvasName().length() > 200) {
            throw new ServiceException("画布名称不能超过 200 个字符");
        }
        if (entity.getWidth() == null) {
            entity.setWidth(DEFAULT_WIDTH);
        }
        if (entity.getHeight() == null) {
            entity.setHeight(DEFAULT_HEIGHT);
        }
        if (entity.getSortOrder() == null) {
            Integer max = studioCanvasRepository.selectMaxSortOrder(entity.getProjectId());
            entity.setSortOrder(max == null ? 0 : max + 1);
        }
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(entity.getCreateBy());
        entity.setUpdateTime(entity.getCreateTime());
        entity.setDelFlag("0");
        entity.setRevision(0);
        entity.setDeletedAt(null);
        studioCanvasRepository.insert(entity);
        return entity.getId();
    }

    /**
     * 更新画布元信息（名称 / 尺寸等），返回新 revision。
     */
    @Transactional(rollbackFor = Exception.class)
    public int update(StudioCanvas entity) {
        if (entity.getId() == null) {
            throw new ServiceException("画布ID不能为空");
        }
        if (entity.getRevision() == null) {
            throw new ServiceException("缺少版本号，无法保存");
        }
        if (StringUtils.isNotBlank(entity.getCanvasName()) && entity.getCanvasName().length() > 200) {
            throw new ServiceException("画布名称不能超过 200 个字符");
        }
        entity.setUpdateBy(LoginHelper.getUserIdStr());
        int rows = studioCanvasRepository.updateWithRevision(entity);
        if (rows == 0) {
            throw new ServiceException("该画布已被其他会话修改，请刷新后重试");
        }
        return entity.getRevision() + 1;
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateSortOrders(List<Map<String, Object>> orders) {
        if (orders == null || orders.isEmpty()) {
            return;
        }
        for (Map<String, Object> item : orders) {
            Object idObj = item.get("id");
            Object orderObj = item.get("sortOrder");
            if (idObj == null || orderObj == null) {
                continue;
            }
            Long id;
            Integer sortOrder;
            try {
                id = Long.valueOf(String.valueOf(idObj));
                sortOrder = Integer.valueOf(String.valueOf(orderObj));
            } catch (NumberFormatException e) {
                log.warn("[StudioCanvas] 跳过非法排序参数: {}", item);
                continue;
            }
            studioCanvasRepository.updateSortOrder(id, sortOrder);
        }
    }

    /** 软进回收站（N3）；项目至少保留一张活跃画布 */
    @Transactional(rollbackFor = Exception.class)
    public void softDeleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的画布");
        }
        // 取首条所在项目做「至少留一活画布」门禁
        StudioCanvas first = studioCanvasRepository.selectById(ids.get(0));
        if (first == null || first.getProjectId() == null) {
            throw new ServiceException("画布不存在");
        }
        int active = studioCanvasRepository.countActiveByProject(first.getProjectId());
        if (active - ids.size() < 1) {
            throw new ServiceException("至少保留一张画布，无法全部移入回收站");
        }
        studioCanvasRepository.softDeleteByIds(ids);
    }

    /** 从回收站恢复 */
    @Transactional(rollbackFor = Exception.class)
    public void restoreByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要恢复的画布");
        }
        int rows = studioCanvasRepository.restoreByIds(ids);
        if (rows == 0) {
            throw new ServiceException("没有可恢复的画布");
        }
    }

    /** 回收站彻底删除（逻辑删 del_flag） */
    @Transactional(rollbackFor = Exception.class)
    public void purgeByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要彻底删除的画布");
        }
        int rows = studioCanvasRepository.purgeByIds(ids);
        if (rows == 0) {
            throw new ServiceException("没有可彻底删除的画布");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return;
        }
        studioCanvasRepository.deleteByProjectId(projectId);
    }

    /**
     * 画布移入/移出文件夹（folderId=null 回根）。文档 17 C9。
     */
    @Transactional(rollbackFor = Exception.class)
    public void assignFolder(Long canvasId, Long folderId) {
        if (canvasId == null) {
            throw new ServiceException("画布ID不能为空");
        }
        StudioCanvas canvas = studioCanvasRepository.selectById(canvasId);
        if (canvas == null || canvas.getDeletedAt() != null) {
            throw new ServiceException("画布不存在或已在回收站");
        }
        if (folderId != null) {
            StudioFolder folder = studioFolderRepository.selectById(folderId);
            if (folder == null) {
                throw new ServiceException("文件夹不存在");
            }
            if (!folder.getProjectId().equals(canvas.getProjectId())) {
                throw new ServiceException("文件夹与画布不在同一项目");
            }
        }
        int rows = studioCanvasRepository.updateFolderId(canvasId, folderId);
        if (rows == 0) {
            throw new ServiceException("更新画布文件夹失败");
        }
    }
}

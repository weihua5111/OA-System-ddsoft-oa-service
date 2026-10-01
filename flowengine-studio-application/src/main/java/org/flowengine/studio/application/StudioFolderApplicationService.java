package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.domain.model.entity.StudioFolder;
import org.flowengine.studio.domain.repository.StudioCanvasRepository;
import org.flowengine.studio.domain.repository.StudioFolderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 画布文件夹应用服务（文档 17 C9）
 * <p>
 * 删夹：夹内画布 folder_id 置空回根，不级联软删画布。
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class StudioFolderApplicationService {

    private final StudioFolderRepository studioFolderRepository;
    private final StudioCanvasRepository studioCanvasRepository;
    /** 20261001-audit（G4-4）：文件夹归属校验统一入口 */
    private final StudioAccessGuard studioAccessGuard;

    private static final String DEFAULT_NAME = "文件夹";

    public List<StudioFolder> selectListByProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertProjectAccessible(projectId);
        return studioFolderRepository.selectListByProject(projectId);
    }

    public StudioFolder selectById(Long id) {
        StudioFolder folder = studioFolderRepository.selectById(id);
        if (folder == null) {
            throw new ServiceException("文件夹不存在");
        }
        studioAccessGuard.assertProjectAccessible(folder.getProjectId());
        return folder;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(StudioFolder entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        studioAccessGuard.assertProjectAccessible(entity.getProjectId());
        if (StringUtils.isBlank(entity.getFolderName())) {
            entity.setFolderName(DEFAULT_NAME);
        }
        if (entity.getFolderName().length() > 200) {
            throw new ServiceException("文件夹名称不能超过 200 个字符");
        }
        if (entity.getSortOrder() == null) {
            Integer max = studioFolderRepository.selectMaxSortOrder(entity.getProjectId());
            entity.setSortOrder(max == null ? 0 : max + 1);
        }
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(entity.getCreateBy());
        entity.setUpdateTime(entity.getCreateTime());
        entity.setDelFlag("0");
        studioFolderRepository.insert(entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(StudioFolder entity) {
        if (entity.getId() == null) {
            throw new ServiceException("文件夹ID不能为空");
        }
        StudioFolder existing = studioFolderRepository.selectById(entity.getId());
        if (existing == null) {
            throw new ServiceException("文件夹不存在");
        }
        // 20261001-audit（G4-4）
        studioAccessGuard.assertProjectAccessible(existing.getProjectId());
        if (StringUtils.isNotBlank(entity.getFolderName())) {
            if (entity.getFolderName().length() > 200) {
                throw new ServiceException("文件夹名称不能超过 200 个字符");
            }
            existing.setFolderName(entity.getFolderName());
        }
        if (entity.getSortOrder() != null) {
            existing.setSortOrder(entity.getSortOrder());
        }
        existing.setUpdateBy(LoginHelper.getUserIdStr());
        existing.setUpdateTime(LocalDateTime.now());
        studioFolderRepository.updateById(existing);
    }

    /**
     * 删除文件夹：夹内画布回根，再逻辑删夹。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的文件夹");
        }
        for (Long id : ids) {
            StudioFolder folder = studioFolderRepository.selectById(id);
            if (folder == null) {
                continue;
            }
            // 20261001-audit（G4-4）：删除前逐条校验文件夹归属
            studioAccessGuard.assertProjectAccessible(folder.getProjectId());
            studioCanvasRepository.clearFolderId(id);
        }
        int rows = studioFolderRepository.deleteByIds(ids);
        if (rows == 0) {
            throw new ServiceException("没有可删除的文件夹");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return;
        }
        studioFolderRepository.deleteByProjectId(projectId);
    }
}

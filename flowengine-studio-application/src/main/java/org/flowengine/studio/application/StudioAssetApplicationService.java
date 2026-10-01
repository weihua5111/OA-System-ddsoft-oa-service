package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.studio.domain.model.entity.StudioAsset;
import org.flowengine.studio.domain.repository.StudioAssetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Studio 素材应用服务（DDD Application 层）
 * <p>
 * 本表只登记素材引用，不承载文件本体：上传走既有文件服务，
 * 这里存的是「这个文件被本项目的画布引用了」这条关系与元信息。
 * 好处是不把二进制灌进业务库，素材也能被多个项目复用同一份文件。
 *
 * @author chenweihua
 */
@RequiredArgsConstructor
@Service
public class StudioAssetApplicationService {

    private final StudioAssetRepository studioAssetRepository;
    /** 20261001-audit（G4-4）：素材归属校验统一入口 */
    private final StudioAccessGuard studioAccessGuard;

    /** 素材名称长度上限，与建表语句的 VARCHAR(300) 对齐 */
    private static final int MAX_NAME_LENGTH = 300;

    /** 允许的素材类型，与建表语句的默认值及前端资源面板的分组保持一致 */
    private static final Set<String> ALLOWED_TYPES = Set.of("image", "video", "font", "other");

    /**
     * 登记素材引用
     *
     * @return 新素材 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(StudioAsset entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("所属项目ID不能为空");
        }
        // 20261001-audit（G4-4）：新增素材必须归属当前用户项目
        studioAccessGuard.assertProjectAccessible(entity.getProjectId());
        if (StringUtils.isBlank(entity.getAssetName())) {
            throw new ServiceException("素材名称不能为空");
        }
        if (entity.getAssetName().length() > MAX_NAME_LENGTH) {
            throw new ServiceException("素材名称不能超过 " + MAX_NAME_LENGTH + " 个字符");
        }
        if (StringUtils.isBlank(entity.getFileUrl())) {
            throw new ServiceException("素材文件地址不能为空");
        }
        if (StringUtils.isBlank(entity.getAssetType())) {
            entity.setAssetType("image");
        } else if (!ALLOWED_TYPES.contains(entity.getAssetType())) {
            throw new ServiceException("素材类型只能是 image / video / font / other");
        }
        if (entity.getFileSize() != null && entity.getFileSize() < 0) {
            throw new ServiceException("素材文件大小不能为负数");
        }
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(entity.getCreateBy());
        entity.setUpdateTime(entity.getCreateTime());
        entity.setDelFlag("0");
        studioAssetRepository.insert(entity);
        return entity.getId();
    }

    /**
     * 某项目的素材列表。assetType 为空则全部；有值必须落在允许类型里。
     * 20260919-chenweihua
     */
    public List<StudioAsset> selectListByProject(Long projectId, String assetType) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        // 20261001-audit（G4-4）
        studioAccessGuard.assertProjectAccessible(projectId);
        String type = StringUtils.isBlank(assetType) ? null : assetType;
        if (type != null && !ALLOWED_TYPES.contains(type)) {
            throw new ServiceException("素材类型只能是 image / video / font / other");
        }
        return studioAssetRepository.selectListByProject(projectId, type);
    }

    /**
     * 批量逻辑删除素材登记。文件本体仍在文件服务，这里只摘引用。
     * 20260919-chenweihua
     */
@Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的素材");
        }
        studioAccessGuard.assertEntitiesAccessible(ids, id -> {
            StudioAsset a = studioAssetRepository.selectById(id);
            return a == null ? null : a.getProjectId();
        }, "素材");
        studioAssetRepository.deleteByIds(ids);
    }
        /**
     * 删项目时级联逻辑删除该项目全部素材登记（G4-3）。
     * 归属校验由项目删除入口统一完成，本方法不重复校验。
     *
     * @return 删除行数
     */
    public int deleteByProjectId(Long projectId) {
        return studioAssetRepository.deleteByProjectId(projectId);
    }
}

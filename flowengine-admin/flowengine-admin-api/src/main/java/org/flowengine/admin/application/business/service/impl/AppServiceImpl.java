package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.AppService;
import org.flowengine.admin.application.dto.AppPageDTO;
import org.flowengine.admin.application.vo.AppTreeVO;
import org.flowengine.admin.application.vo.AppVersionVO;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.AppEntity;
import org.flowengine.admin.infrastructure.business.mapper.AppMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 应用服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppServiceImpl implements AppService {

    private final AppMapper appMapper;

    @Override
    public List<AppEntity> listByClassifyId(Long classifyId) {
        LambdaQueryWrapper<AppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AppEntity::getCategoryId, classifyId)
               .eq(AppEntity::getStatus, AppEntity.STATUS_ENABLED)
               .orderByAsc(AppEntity::getSort);
        return appMapper.selectList(wrapper);
    }

    @Override
    public AppEntity getById(Long id) {
        return appMapper.selectById(id);
    }

    @Override
    public List<AppEntity> list() {
        LambdaQueryWrapper<AppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(AppEntity::getSort);
        return appMapper.selectList(wrapper);
    }

    @Override
    public List<AppEntity> listShow() {
        LambdaQueryWrapper<AppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AppEntity::getStatus, AppEntity.STATUS_ENABLED)
               .eq(AppEntity::getIsShow, AppEntity.SHOW)
               .orderByAsc(AppEntity::getSort);
        return appMapper.selectList(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveApp(Object entity) {
        if (entity instanceof AppEntity appEntity) {
            if (appEntity.getId() != null) {
                return appMapper.updateById(appEntity) > 0;
            } else {
                return appMapper.insert(appEntity) > 0;
            }
        } else if (entity instanceof org.flowengine.admin.application.dto.AppSaveDTO dto) {
            AppEntity appEntity = dto.toEntity();
            if (appEntity.getId() != null) {
                return appMapper.updateById(appEntity) > 0;
            } else {
                return appMapper.insert(appEntity) > 0;
            }
        }
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteApp(Long id) {
        return appMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteBatch(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        return appMapper.deleteBatchIds(ids) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enable(Long id) {
        AppEntity entity = appMapper.selectById(id);
        if (entity != null) {
            entity.setStatus(AppEntity.STATUS_ENABLED);
            return appMapper.updateById(entity) > 0;
        }
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disable(Long id) {
        AppEntity entity = appMapper.selectById(id);
        if (entity != null) {
            entity.setStatus(AppEntity.STATUS_DISABLED);
            return appMapper.updateById(entity) > 0;
        }
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean install(Long id) {
        AppEntity entity = appMapper.selectById(id);
        if (entity != null) {
            entity.setInstallStatus(AppEntity.INSTALL_STATUS_INSTALLED);
            return appMapper.updateById(entity) > 0;
        }
        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean uninstall(Long id) {
        AppEntity entity = appMapper.selectById(id);
        if (entity != null) {
            entity.setInstallStatus(AppEntity.INSTALL_STATUS_UNINSTALLED);
            return appMapper.updateById(entity) > 0;
        }
        return false;
    }

    @Override
    public List<AppTreeVO> getTree() {
        List<AppEntity> allList = list();
        return buildTree(allList, 0L);
    }

    private List<AppTreeVO> buildTree(List<AppEntity> allList, Long parentId) {
        List<AppTreeVO> tree = new ArrayList<>();
        for (AppEntity entity : allList) {
            if ((entity.getCategoryId() != null && entity.getCategoryId().equals(parentId))
                    || (parentId == 0L && entity.getCategoryId() == null)) {
                AppTreeVO vo = new AppTreeVO();
                vo.setId(entity.getId());
                vo.setName(entity.getAppName());
                vo.setIcon(entity.getIcon());
                vo.setUrl(entity.getUrl());
                vo.setOpenType(entity.getOpenType());
                vo.setSort(entity.getSort());
                vo.setStatus(entity.getStatus());
                vo.setInstallStatus(entity.getInstallStatus());
                vo.setType("app");
                tree.add(vo);
            }
        }
        return tree;
    }

    @Override
    public Object page(AppPageDTO dto) {
        Page<AppEntity> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        LambdaQueryWrapper<AppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.hasText(dto.getAppName()), AppEntity::getAppName, dto.getAppName())
               .like(StringUtils.hasText(dto.getAppCode()), AppEntity::getAppCode, dto.getAppCode())
               .eq(dto.getCategoryId() != null, AppEntity::getCategoryId, dto.getCategoryId())
               .eq(StringUtils.hasText(dto.getStatus()), AppEntity::getStatus, dto.getStatus())
               .orderByDesc(AppEntity::getCreateTime);
        Page<AppEntity> result = appMapper.selectPage(page, wrapper);
        return PageVO.of(result.getRecords(), result.getTotal(), (long) dto.getPageNum(), (long) dto.getPageSize());
    }

    @Override
    public List<AppEntity> listEnabled() {
        LambdaQueryWrapper<AppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AppEntity::getStatus, AppEntity.STATUS_ENABLED)
               .orderByAsc(AppEntity::getSort);
        return appMapper.selectList(wrapper);
    }

    @Override
    public List<AppEntity> listInstalled() {
        LambdaQueryWrapper<AppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AppEntity::getInstallStatus, AppEntity.INSTALL_STATUS_INSTALLED)
               .eq(AppEntity::getStatus, AppEntity.STATUS_ENABLED)
               .orderByAsc(AppEntity::getSort);
        return appMapper.selectList(wrapper);
    }

    @Override
    public List<AppEntity> listByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return appMapper.selectBatchIds(ids);
    }

    @Override
    public boolean checkCodeUnique(AppEntity entity) {
        LambdaQueryWrapper<AppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AppEntity::getAppCode, entity.getAppCode());
        if (entity.getId() != null) {
            wrapper.ne(AppEntity::getId, entity.getId());
        }
        return appMapper.selectCount(wrapper) == 0;
    }

    @Override
    public boolean checkNameUnique(AppEntity entity) {
        LambdaQueryWrapper<AppEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AppEntity::getAppName, entity.getAppName());
        if (entity.getId() != null) {
            wrapper.ne(AppEntity::getId, entity.getId());
        }
        return appMapper.selectCount(wrapper) == 0;
    }

    @Override
    public List<AppVersionVO> getVersions(Long appId) {
        return List.of();
    }

    @Override
    public AppEntity export(Long id) {
        return appMapper.selectById(id);
    }

    @Override
    public AppEntity importApp(AppEntity app) {
        appMapper.insert(app);
        return app;
    }
}

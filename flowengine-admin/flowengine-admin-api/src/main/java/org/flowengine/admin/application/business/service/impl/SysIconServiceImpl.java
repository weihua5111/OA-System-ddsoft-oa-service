package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.SysIconService;
import org.flowengine.admin.domain.model.business.entity.SysIcon;
import org.flowengine.admin.domain.model.business.entity.SysIconCollection;
import org.flowengine.admin.infrastructure.business.mapper.SysIconCollectionMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysIconMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SysIconServiceImpl implements SysIconService {

    private final SysIconMapper iconMapper;
    private final SysIconCollectionMapper collectionMapper;

    @Override
    public List<SysIcon> listAll() {
        return iconMapper.selectAllActive();
    }

    @Override
    public List<SysIcon> listSystemIcons() {
        return iconMapper.selectSystemIcons();
    }

    @Override
    public List<SysIcon> listByOperation(String operation) {
        return iconMapper.selectByOperation(operation);
    }

    @Override
    public List<SysIcon> listMyCollection(Long userId) {
        var collections = collectionMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysIconCollection>()
                .eq(SysIconCollection::getUserId, userId)
                .eq(SysIconCollection::getDelFlag, "0")
        );
        if (collections.isEmpty()) {
            return List.of();
        }
        var iconIds = collections.stream().map(SysIconCollection::getIconId).toList();
        return iconMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysIcon>()
                .in(SysIcon::getId, iconIds)
                .eq(SysIcon::getDelFlag, "0")
        );
    }

    @Override
    public SysIcon getById(Long id) {
        return iconMapper.selectById(id);
    }

    @Override
    @Transactional
    public boolean save(SysIcon icon) {
        if (icon.getId() == null) {
            return iconMapper.insert(icon) > 0;
        }
        return iconMapper.updateById(icon) > 0;
    }

    @Override
    @Transactional
    public boolean deleteById(Long id) {
        return iconMapper.deleteById(id) > 0;
    }

    @Transactional
    public boolean addCollection(Long userId, String userName, Long iconId) {
        SysIconCollection coll = new SysIconCollection();
        coll.setUserId(userId);
        coll.setUserName(userName);
        coll.setIconId(iconId);
        return collectionMapper.insert(coll) > 0;
    }

    @Override
    public boolean removeCollection(Long userId, Long iconId) {
        return collectionMapper.delete(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysIconCollection>()
                .eq(SysIconCollection::getUserId, userId)
                .eq(SysIconCollection::getIconId, iconId)
        ) > 0;
    }

    @Override
    public List<String> listCategories() {
        return iconMapper.selectCategories();
    }

    @Override
    @Transactional
    public SysIcon registerIcon(String fileName, String fileHref, Long userId, String userName, String category) {
        // 20261123-chenweihua：本方法只做业务登记，字节来自统一入口。
        // 仍然守住图标场景的约束：必须落在 avatar 模块目录、必须是图片后缀——
        // avatar 在 security.excludes 里是匿名可读静态映射，放 html/svg 进去等于同源存储型 XSS。
        String href = FileStorageUtils.requireValidHref(fileHref, FileStorageUtils.MODULE_AVATAR);
        String suffix = FileSecurityValidator.extractSuffix(href);
        if (!ICON_ALLOWED_EXTENSIONS.contains(suffix)) {
            throw new ServiceException("图标仅支持图片格式: " + ICON_ALLOWED_EXTENSIONS + "，收到: ." + suffix);
        }

        SysIcon icon = new SysIcon();
        icon.setName(fileName);
        icon.setImage(href);
        icon.setOperation(SysIcon.OPERATION_USER);
        icon.setType("user");
        icon.setUserId(userId);
        icon.setUserName(userName);
        icon.setCategory(category);
        icon.setStatus(SysIcon.STATUS_NORMAL);
        icon.setSort(0);
        iconMapper.insert(icon);
        return icon;
    }

    /**
     * 图标允许的扩展名白名单（图片类）。
     * 明确不含 svg/xml/html——它们在匿名可读目录下是脚本载体。
     */
    private static final java.util.Set<String> ICON_ALLOWED_EXTENSIONS =
            java.util.Set.of("png", "jpg", "jpeg", "gif", "webp", "bmp", "ico");
}

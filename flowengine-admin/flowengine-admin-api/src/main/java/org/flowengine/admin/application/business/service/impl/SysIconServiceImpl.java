package org.flowengine.admin.application.business.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.SysIconService;
import org.flowengine.admin.domain.model.business.entity.SysIcon;
import org.flowengine.admin.domain.model.business.entity.SysIconCollection;
import org.flowengine.admin.infrastructure.business.mapper.SysIconCollectionMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysIconMapper;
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
    public SysIcon uploadIcon(MultipartFile file, Long userId, String userName, String category) {
        try {
            // 使用统一的文件存储工具类，按avatar模块+年月分类
            String saveDir = FileStorageUtils.ensureDirectory(FileStorageUtils.MODULE_AVATAR);
            String originalFilename = file.getOriginalFilename();
            String suffix = originalFilename != null && originalFilename.contains(".")
                ? originalFilename.substring(originalFilename.lastIndexOf(".") + 1).toLowerCase()
                : "";
            String savedName = UUID.randomUUID() + "." + suffix;
            Path filePath = Paths.get(saveDir + savedName);
            Files.write(filePath, file.getBytes());

            // 生成访问URL（使用相对路径）
            String imageUrl = FileStorageUtils.buildRelativePath(FileStorageUtils.MODULE_AVATAR, savedName);

            SysIcon icon = new SysIcon();
            icon.setName(originalFilename);
            icon.setImage(imageUrl);
            icon.setOperation(SysIcon.OPERATION_USER);
            icon.setType("user");
            icon.setUserId(userId);
            icon.setUserName(userName);
            icon.setCategory(category);
            icon.setStatus(SysIcon.STATUS_NORMAL);
            icon.setSort(0);
            iconMapper.insert(icon);
            return icon;
        } catch (IOException e) {
            throw new RuntimeException("保存图标文件失败", e);
        }
    }
}

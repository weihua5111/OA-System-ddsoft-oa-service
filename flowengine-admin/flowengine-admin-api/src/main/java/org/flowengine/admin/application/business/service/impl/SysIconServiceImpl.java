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
    public SysIcon uploadIcon(MultipartFile file, Long userId, String userName, String category) {
        // 安全整改（SEC-29-03）：原实现没有任何扩展名校验——图标目录（avatar）在
        // security.excludes 里是匿名可读的静态映射（/avatar/*/*.*），上传 x.html 即形成
        // 同源存储型 XSS；后缀又直接取自原始文件名不做字符集校验（a.sh/p → 后缀 "sh/p"）。
        // 现对齐其余上传入口：统一 FileSecurityValidator.validate（黑名单+魔数+内容特征）
        // + extractSuffix（统一后缀提取口径）+ 图标场景的扩展名白名单（图片类，明确排除 svg——
        // svg 可携带脚本，落在匿名目录同样是 XSS 载体）。
        FileSecurityValidator.ValidationResult check = FileSecurityValidator.validate(file);
        if (!check.isValid()) {
            throw new ServiceException(check.getMessage());
        }
        String originalFilename = file.getOriginalFilename();
        String suffix = FileSecurityValidator.extractSuffix(originalFilename);
        if (!ICON_ALLOWED_EXTENSIONS.contains(suffix)) {
            throw new ServiceException("图标仅支持图片格式: " + ICON_ALLOWED_EXTENSIONS + "，收到: ." + suffix);
        }

        try {
            // 使用统一的文件存储工具类，按avatar模块+年月分类
            String savedName = UUID.randomUUID() + "." + suffix;
            // buildFilePath 内含片段白名单校验（validateSegment），不再手拼 Paths.get(saveDir + name)
            Path filePath = Paths.get(FileStorageUtils.buildFilePath(FileStorageUtils.MODULE_AVATAR, savedName));
            Files.createDirectories(filePath.getParent());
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

    /**
     * 图标允许的扩展名白名单（图片类）。
     * 明确不含 svg/xml/html——它们在匿名可读目录下是脚本载体。
     */
    private static final java.util.Set<String> ICON_ALLOWED_EXTENSIONS =
            java.util.Set.of("png", "jpg", "jpeg", "gif", "webp", "bmp", "ico");
}

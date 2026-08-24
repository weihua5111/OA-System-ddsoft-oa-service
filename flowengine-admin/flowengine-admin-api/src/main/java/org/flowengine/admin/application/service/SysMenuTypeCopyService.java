package org.flowengine.admin.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.entity.SysMenuEntity;
import org.flowengine.admin.domain.entity.SysMenuExtend;
import org.flowengine.admin.domain.entity.SysMenuType;
import org.flowengine.admin.infrastructure.mapper.SysMenuExtendMapper;
import org.flowengine.admin.infrastructure.mapper.SysMenuTypeMapper;
import org.flowengine.admin.infrastructure.mapper.SysMenuMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class SysMenuTypeCopyService {

    private final SysMenuExtendMapper menuExtendMapper;
    private final SysMenuTypeMapper menuTypeMapper;
    private final SysMenuMapper menuMapper;

    @Transactional(rollbackFor = Exception.class)
    public Long copyMenuType(Long sourceTypeId, String newTypeName, String userId) {
        SysMenuType sourceType = menuTypeMapper.selectById(sourceTypeId);
        if (sourceType == null) {
            throw new ServiceException("Menu type not found, typeId=" + sourceTypeId);
        }

        SysMenuType newType = new SysMenuType();
        newType.setName(newTypeName);
        newType.setStatus("1");
        newType.setCreateBy(userId);
        newType.setOrderNum(sourceType.getOrderNum());
        menuTypeMapper.insert(newType);

        List<SysMenuEntity> sourceMenus = menuMapper.selectByTypeId(sourceTypeId);
        if (sourceMenus == null || sourceMenus.isEmpty()) {
            return newType.getId();
        }

        Map<Long, List<Long>> parentChildrenMap = new HashMap<>();
        List<SysMenuEntity> rootMenus = new ArrayList<>();

        for (SysMenuEntity menu : sourceMenus) {
            Long parentId = menu.getParentId();
            if (parentId == null || parentId == 0L) {
                rootMenus.add(menu);
            } else {
                parentChildrenMap.computeIfAbsent(parentId, k -> new ArrayList<>()).add(menu.getMenuId());
            }
        }

        Map<Long, Long> idMapping = new HashMap<>();
        AtomicInteger sortOrder = new AtomicInteger(1);

        for (SysMenuEntity rootMenu : rootMenus) {
            copyMenuRecursive(rootMenu, 0L, newType.getId(), parentChildrenMap, idMapping, sortOrder, userId);
        }

        return newType.getId();
    }

    private void copyMenuRecursive(SysMenuEntity source, Long newParentId, Long newTypeId,
                                   Map<Long, List<Long>> parentChildrenMap,
                                   Map<Long, Long> idMapping, AtomicInteger sortOrder, String userId) {
        SysMenuEntity newMenu = new SysMenuEntity();
        newMenu.setMenuName(source.getMenuName());
        newMenu.setParentId(newParentId);
        newMenu.setTypeId(newTypeId);
        newMenu.setPath(source.getPath());
        newMenu.setComponent(source.getComponent());
        newMenu.setIcon(source.getIcon());
        newMenu.setSort(sortOrder.getAndIncrement());
        newMenu.setStatus("0");
        newMenu.setCreateBy(userId);
        menuMapper.insert(newMenu);

        idMapping.put(source.getMenuId(), newMenu.getMenuId());

        copyMenuExtend(source.getMenuId(), newMenu.getMenuId());

        List<Long> childIds = parentChildrenMap.get(source.getMenuId());
        if (childIds != null && !childIds.isEmpty()) {
            for (Long childId : childIds) {
                SysMenuEntity childMenu = menuMapper.selectById(childId);
                if (childMenu != null) {
                    copyMenuRecursive(childMenu, newMenu.getMenuId(), newTypeId, parentChildrenMap, idMapping, sortOrder, userId);
                }
            }
        }
    }

    private void copyMenuExtend(Long sourceMenuId, Long newMenuId) {
        SysMenuExtend sourceExtend = menuExtendMapper.selectByMenuId(sourceMenuId);
        if (sourceExtend != null) {
            SysMenuExtend newExtend = new SysMenuExtend();
            newExtend.setMenuId(newMenuId);
            newExtend.setVerifyType(sourceExtend.getVerifyType());
            newExtend.setVerifyPassword(sourceExtend.getVerifyPassword());
            newExtend.setVerifyUserIds(sourceExtend.getVerifyUserIds());
            newExtend.setVerifyDeptIds(sourceExtend.getVerifyDeptIds());
            newExtend.setVerifyRoleIds(sourceExtend.getVerifyRoleIds());
            newExtend.setSelectedColor(sourceExtend.getSelectedColor());
            newExtend.setSelectedFontSize(sourceExtend.getSelectedFontSize());
            newExtend.setBackgroundColor(sourceExtend.getBackgroundColor());
            newExtend.setFontSize(sourceExtend.getFontSize());
            newExtend.setIconType(sourceExtend.getIconType());
            newExtend.setMicroscale(sourceExtend.getMicroscale());
            newExtend.setMicroscaleUrl(sourceExtend.getMicroscaleUrl());
            newExtend.setBadgeFormat(sourceExtend.getBadgeFormat());
            newExtend.setBadgePosition(sourceExtend.getBadgePosition());
            newExtend.setContextMenuId(sourceExtend.getContextMenuId());
            newExtend.setCreateBy(newMenuId.toString());
            menuExtendMapper.insert(newExtend);
        }
    }
}

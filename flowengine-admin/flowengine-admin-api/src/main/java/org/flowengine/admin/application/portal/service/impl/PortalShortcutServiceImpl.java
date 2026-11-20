package org.flowengine.admin.application.portal.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.portal.dto.PortalShortcutSaveDTO;
import org.flowengine.admin.application.portal.service.PortalShortcutService;
import org.flowengine.admin.domain.entity.PortalShortcutEntity;
import org.flowengine.admin.infrastructure.mapper.PortalShortcutMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 门户快捷方式服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PortalShortcutServiceImpl implements PortalShortcutService {

    private final PortalShortcutMapper shortcutMapper;

    @Override
    public List<PortalShortcutEntity> getUserShortcuts(Long userId) {
        return shortcutMapper.selectByUserId(userId);
    }

    @Override
    public PortalShortcutEntity getShortcutById(String id) {
        return shortcutMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveShortcut(PortalShortcutSaveDTO dto) {
        PortalShortcutEntity entity = new PortalShortcutEntity();
        BeanUtil.copyProperties(dto, entity);

        if (dto.getId() != null && !dto.getId().isEmpty()) {
            entity.setUpdateTime(LocalDateTime.now());
            return shortcutMapper.updateShortcut(entity) > 0;
        } else {
            entity.setId(IdUtil.fastSimpleUUID());
            entity.setDelFlag("0");
            entity.setCreateTime(LocalDateTime.now());
            entity.setUpdateTime(LocalDateTime.now());
            return shortcutMapper.insertShortcut(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteShortcut(String id) {
        return shortcutMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteShortcuts(List<String> ids) {
        return shortcutMapper.deleteByIds(ids) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean batchSaveShortcuts(Long userId, List<PortalShortcutSaveDTO> shortcuts) {
        shortcutMapper.deleteByIds(
            shortcutMapper.selectByUserId(userId).stream()
                .map(PortalShortcutEntity::getId)
                .toList()
        );

        for (PortalShortcutSaveDTO dto : shortcuts) {
            dto.setUserId(userId);
            saveShortcut(dto);
        }
        return true;
    }

    @Override
    public List<PortalShortcutEntity> getSystemShortcuts() {
        List<PortalShortcutEntity> shortcuts = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        shortcuts.add(createSystemShortcut("approve", "审批", "/icons/approve.svg", "/workflow/todo", "审批应用"));
        shortcuts.add(createSystemShortcut("attendance", "考勤", "/icons/attendance.svg", "/hr/attendance/punch", "考勤应用"));
        shortcuts.add(createSystemShortcut("calendar", "日程", "/icons/calendar.svg", "/calendar", "日程应用"));
        shortcuts.add(createSystemShortcut("mail", "邮件", "/icons/mail.svg", "/mail", "邮件应用"));
        shortcuts.add(createSystemShortcut("drive", "云盘", "/icons/drive.svg", "/drive", "云盘应用"));
        shortcuts.add(createSystemShortcut("meeting", "会议", "/icons/meeting.svg", "/meeting", "会议应用"));
        shortcuts.add(createSystemShortcut("report", "报表", "/icons/report.svg", "/report", "报表应用"));
        shortcuts.add(createSystemShortcut("contact", "通讯录", "/icons/contact.svg", "/contact", "通讯录应用"));

        return shortcuts;
    }

    private PortalShortcutEntity createSystemShortcut(String externalApp, String name, String icon, String url, String remark) {
        PortalShortcutEntity shortcut = new PortalShortcutEntity();
        shortcut.setId("sys_" + externalApp);
        shortcut.setName(name);
        shortcut.setIcon(icon);
        shortcut.setUrl(url);
        shortcut.setShortcutType(PortalShortcutEntity.SHORTCUT_TYPE_SYSTEM);
        shortcut.setExternalApp(externalApp);
        shortcut.setSortNo(1);
        shortcut.setStatus(PortalShortcutEntity.STATUS_NORMAL);
        shortcut.setCreateBy("system");
        shortcut.setCreateTime(LocalDateTime.now());
        shortcut.setUpdateBy("system");
        shortcut.setUpdateTime(LocalDateTime.now());
        shortcut.setDelFlag("0");
        return shortcut;
    }
}

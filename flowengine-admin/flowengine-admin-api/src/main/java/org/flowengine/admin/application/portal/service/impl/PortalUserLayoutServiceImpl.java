package org.flowengine.admin.application.portal.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.portal.dto.PortalUserLayoutSaveDTO;
import org.flowengine.admin.application.portal.service.PortalUserLayoutService;
import org.flowengine.admin.domain.entity.PortalPanelEntity;
import org.flowengine.admin.domain.entity.PortalUserLayoutEntity;
import org.flowengine.admin.infrastructure.mapper.PortalPanelMapper;
import org.flowengine.admin.infrastructure.mapper.PortalUserLayoutMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 门户用户布局服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PortalUserLayoutServiceImpl implements PortalUserLayoutService {

    private final PortalUserLayoutMapper layoutMapper;
    private final PortalPanelMapper panelMapper;

    @Override
    public List<PortalUserLayoutEntity> getUserLayouts(Long userId) {
        return layoutMapper.selectByUserId(userId);
    }

    @Override
    public PortalUserLayoutEntity getLayoutById(String id) {
        return layoutMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveLayout(PortalUserLayoutSaveDTO dto) {
        PortalUserLayoutEntity entity = new PortalUserLayoutEntity();
        BeanUtil.copyProperties(dto, entity);

        if (dto.getId() != null && !dto.getId().isEmpty()) {
            entity.setUpdateTime(LocalDateTime.now());
            if ("1".equals(dto.getIsDefault())) {
                layoutMapper.clearDefaultLayout(dto.getUserId(), dto.getLayoutType());
            }
            return layoutMapper.updateLayout(entity) > 0;
        } else {
            entity.setId(IdUtil.fastSimpleUUID());
            entity.setDelFlag("0");
            entity.setCreateTime(LocalDateTime.now());
            entity.setUpdateTime(LocalDateTime.now());
            if ("1".equals(dto.getIsDefault())) {
                layoutMapper.clearDefaultLayout(dto.getUserId(), dto.getLayoutType());
            }
            return layoutMapper.insertLayout(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveLayoutConfig(String id, Long userId, String layoutType, String layoutConfig) {
        if (id != null && !id.isEmpty()) {
            PortalUserLayoutEntity existing = layoutMapper.selectById(id);
            if (existing != null) {
                return layoutMapper.updateLayoutConfig(id, layoutConfig, "user", LocalDateTime.now()) > 0;
            }
        }

        PortalUserLayoutEntity defaultLayout = layoutMapper.selectDefaultLayout(userId, layoutType);
        if (defaultLayout != null) {
            return layoutMapper.updateLayoutConfig(defaultLayout.getId(), layoutConfig, "user", LocalDateTime.now()) > 0;
        }

        return false;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteLayout(String id) {
        return layoutMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setDefaultLayout(String id, Long userId, String layoutType) {
        PortalUserLayoutEntity layout = layoutMapper.selectById(id);
        if (layout == null) {
            return false;
        }

        layoutMapper.clearDefaultLayout(userId, layoutType);
        return layoutMapper.setAsDefault(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void initUserLayout(Long userId) {
        List<PortalUserLayoutEntity> existingLayouts = layoutMapper.selectByUserIdAndType(userId, "home");
        if (!existingLayouts.isEmpty()) {
            log.info("用户 {} 已有布局配置，跳过初始化", userId);
            return;
        }

        String defaultConfig = generateDefaultLayoutConfig();
        LocalDateTime now = LocalDateTime.now();

        PortalUserLayoutEntity defaultLayout = new PortalUserLayoutEntity();
        defaultLayout.setId(IdUtil.fastSimpleUUID());
        defaultLayout.setUserId(userId);
        defaultLayout.setLayoutName("默认首页");
        defaultLayout.setLayoutType("home");
        defaultLayout.setLayoutConfig(defaultConfig);
        defaultLayout.setIsDefault("1");
        defaultLayout.setStatus("0");
        defaultLayout.setSortNo(1);
        defaultLayout.setRemark("系统自动创建");
        defaultLayout.setCreateBy("system");
        defaultLayout.setCreateTime(now);
        defaultLayout.setUpdateBy("system");
        defaultLayout.setUpdateTime(now);
        defaultLayout.setDelFlag("0");

        layoutMapper.insertLayout(defaultLayout);
        log.info("为用户 {} 初始化默认首页布局", userId);
    }

    private String generateDefaultLayoutConfig() {
        List<PortalPanelEntity> defaultPanels = panelMapper.selectEnabledPanels();
        List<String> configList = new ArrayList<>();

        for (int i = 0; i < defaultPanels.size(); i++) {
            PortalPanelEntity panel = defaultPanels.get(i);
            StringBuilder sb = new StringBuilder();
            sb.append("{");
            sb.append("\"instanceId\":\"").append(panel.getPanelCode()).append("_").append(System.currentTimeMillis()).append("_").append(i).append("\",");
            sb.append("\"panelId\":\"").append(panel.getId()).append("\",");
            sb.append("\"panelCode\":\"").append(panel.getPanelCode()).append("\",");
            sb.append("\"panelName\":\"").append(panel.getPanelName()).append("\",");
            sb.append("\"componentPath\":\"").append(panel.getComponentPath() != null ? panel.getComponentPath() : "").append("\",");
            sb.append("\"configJson\":\"").append(panel.getConfigJson() != null ? panel.getConfigJson().replace("\"", "\\\"") : "{}").append("\",");
            sb.append("\"dataApi\":\"").append(panel.getDataApi() != null ? panel.getDataApi() : "").append("\",");
            sb.append("\"span\":").append(panel.getDefaultSpan() != null ? panel.getDefaultSpan() : 12).append(",");
            sb.append("\"height\":").append(panel.getDefaultHeight() != null ? panel.getDefaultHeight() : 300).append(",");
            sb.append("\"x\":0,");
            sb.append("\"y\":").append(i).append(",");
            sb.append("\"sort\":").append(i + 1).append(",");
            sb.append("\"collapsed\":false");
            sb.append("}");
            configList.add(sb.toString());
        }

        return "[" + String.join(",", configList) + "]";
    }
}

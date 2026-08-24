package org.flowengine.admin.application.business.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.MobileTabbarService;
import org.flowengine.admin.domain.model.business.entity.MobileTabbar;
import org.flowengine.admin.infrastructure.business.mapper.MobileTabbarMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 移动端TabBar配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MobileTabbarServiceImpl implements MobileTabbarService {

    private final MobileTabbarMapper mobileTabbarMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public List<MobileTabbar> list() {
        return mobileTabbarMapper.selectList(null);
    }

    @Override
    public List<MobileTabbar> listEnabled() {
        return mobileTabbarMapper.selectEnabled();
    }

    @Override
    public MobileTabbar getById(Long id) {
        return mobileTabbarMapper.selectById(id);
    }

    @Override
    public MobileTabbar getByUserId(String userId) {
        return mobileTabbarMapper.selectByUserId(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(MobileTabbar entity) {
        if (entity.getId() != null) {
            log.info("更新移动端TabBar配置, id={}, name={}", entity.getId(), entity.getConfigName());
            return mobileTabbarMapper.updateById(entity) > 0;
        } else {
            log.info("新增移动端TabBar配置, name={}", entity.getConfigName());
            return mobileTabbarMapper.insert(entity) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        log.info("删除移动端TabBar配置, id={}", id);
        return mobileTabbarMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enable(Long id) {
        MobileTabbar entity = mobileTabbarMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setIsEnabled(MobileTabbar.ENABLED);
        log.info("启用移动端TabBar配置, id={}", id);
        return mobileTabbarMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean disable(Long id) {
        MobileTabbar entity = mobileTabbarMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setIsEnabled(MobileTabbar.DISABLED);
        log.info("禁用移动端TabBar配置, id={}", id);
        return mobileTabbarMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addTabBarButton(Long id, MobileTabbar.TabBarButton button) {
        MobileTabbar entity = mobileTabbarMapper.selectById(id);
        if (entity == null) {
            return false;
        }

        List<MobileTabbar.TabBarButton> buttons = parseTabBarButtons(entity.getTabBarButtons());
        if (button.getId() == null || button.getId().isEmpty()) {
            button.setId(UUID.randomUUID().toString());
        }
        buttons.add(button);
        entity.setTabBarButtons(toJson(buttons));

        log.info("添加TabBar按钮, id={}, buttonId={}", id, button.getId());
        return mobileTabbarMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateTabBarButton(Long id, MobileTabbar.TabBarButton button) {
        MobileTabbar entity = mobileTabbarMapper.selectById(id);
        if (entity == null) {
            return false;
        }

        List<MobileTabbar.TabBarButton> buttons = parseTabBarButtons(entity.getTabBarButtons());
        for (int i = 0; i < buttons.size(); i++) {
            if (buttons.get(i).getId().equals(button.getId())) {
                buttons.set(i, button);
                break;
            }
        }
        entity.setTabBarButtons(toJson(buttons));

        log.info("更新TabBar按钮, id={}, buttonId={}", id, button.getId());
        return mobileTabbarMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTabBarButton(Long id, String buttonId) {
        MobileTabbar entity = mobileTabbarMapper.selectById(id);
        if (entity == null) {
            return false;
        }

        List<MobileTabbar.TabBarButton> buttons = parseTabBarButtons(entity.getTabBarButtons());
        buttons.removeIf(b -> b.getId().equals(buttonId));
        entity.setTabBarButtons(toJson(buttons));

        log.info("删除TabBar按钮, id={}, buttonId={}", id, buttonId);
        return mobileTabbarMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addCustomButton(Long id, MobileTabbar.CustomButton button) {
        MobileTabbar entity = mobileTabbarMapper.selectById(id);
        if (entity == null) {
            return false;
        }

        List<MobileTabbar.CustomButton> buttons = parseCustomButtons(entity.getCustomButtons());
        if (button.getId() == null || button.getId().isEmpty()) {
            button.setId(UUID.randomUUID().toString());
        }
        buttons.add(button);
        entity.setCustomButtons(toJson(buttons));

        log.info("添加自定义按钮, id={}, buttonId={}", id, button.getId());
        return mobileTabbarMapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteCustomButton(Long id, String buttonId) {
        MobileTabbar entity = mobileTabbarMapper.selectById(id);
        if (entity == null) {
            return false;
        }

        List<MobileTabbar.CustomButton> buttons = parseCustomButtons(entity.getCustomButtons());
        buttons.removeIf(b -> b.getId().equals(buttonId));
        entity.setCustomButtons(toJson(buttons));

        log.info("删除自定义按钮, id={}, buttonId={}", id, buttonId);
        return mobileTabbarMapper.updateById(entity) > 0;
    }

    // ==================== 私有方法 ====================
    private List<MobileTabbar.TabBarButton> parseTabBarButtons(String json) {
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<MobileTabbar.TabBarButton>>() {});
        } catch (JsonProcessingException e) {
            log.warn("解析TabBar按钮失败, json={}", json, e);
            return new ArrayList<>();
        }
    }

    private List<MobileTabbar.CustomButton> parseCustomButtons(String json) {
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<MobileTabbar.CustomButton>>() {});
        } catch (JsonProcessingException e) {
            log.warn("解析自定义按钮失败, json={}", json, e);
            return new ArrayList<>();
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.warn("序列化JSON失败", e);
            return "[]";
        }
    }
}

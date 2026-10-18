package org.flowengine.tool.application.tool.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.tool.domain.model.tool.entity.ToolTabs;
import org.flowengine.tool.domain.model.tool.entity.ToolTabsChild;
import org.flowengine.tool.infrastructure.tool.mapper.ToolTabsChildMapper;
import org.flowengine.tool.infrastructure.tool.mapper.ToolTabsMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260329-陈伟华-选项卡应用服务
 * 迁移自 jeespring-framework/tabs/
 */
@Service
@RequiredArgsConstructor
public class ToolTabsApplicationService {

    private final ToolTabsMapper tabsMapper;
    private final ToolTabsChildMapper tabsChildMapper;

    public List<ToolTabs> list(String type, String classification) {
        LambdaQueryWrapper<ToolTabs> w = Wrappers.lambdaQuery();
        if (type != null && !type.isBlank()) {
            w.eq(ToolTabs::getType, type);
        }
        if (classification != null && !classification.isBlank()) {
            w.eq(ToolTabs::getClassification, classification);
        }
        w.orderByAsc(ToolTabs::getSort);
        return tabsMapper.selectList(w);
    }

    public ToolTabs getById(String id) {
        return tabsMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public ToolTabs save(ToolTabs tabs, String userId) {
        LocalDateTime now = LocalDateTime.now();
        if (tabs.getId() == null || tabs.getId().isBlank()) {
            tabs.setCreateBy(userId);
            tabs.setCreateTime(now);
            tabs.setUpdateBy(userId);
            tabs.setUpdateTime(now);
            if (tabs.getDelFlag() == null) {
                tabs.setDelFlag("0");
            }
            tabsMapper.insert(tabs);
        } else {
            tabs.setUpdateBy(userId);
            tabs.setUpdateTime(now);
            tabsMapper.updateById(tabs);
        }
        return tabs;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        tabsChildMapper.delete(Wrappers.<ToolTabsChild>lambdaQuery().eq(ToolTabsChild::getTabsId, id));
        return tabsMapper.deleteById(id) > 0;
    }

    public List<ToolTabsChild> listChildren(String tabsId) {
        return tabsChildMapper.selectList(
                Wrappers.<ToolTabsChild>lambdaQuery()
                        .eq(ToolTabsChild::getTabsId, tabsId)
                        .orderByAsc(ToolTabsChild::getSort)
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public ToolTabsChild saveChild(ToolTabsChild child, String userId) {
        LocalDateTime now = LocalDateTime.now();
        if (child.getId() == null || child.getId().isBlank()) {
            child.setCreateBy(userId);
            child.setCreateTime(now);
            child.setUpdateBy(userId);
            child.setUpdateTime(now);
            if (child.getDelFlag() == null) {
                child.setDelFlag("0");
            }
            tabsChildMapper.insert(child);
        } else {
            child.setUpdateBy(userId);
            child.setUpdateTime(now);
            tabsChildMapper.updateById(child);
        }
        return child;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean deleteChild(String id) {
        // R2-F-16：子项删除校验归属（createBy = 登录人），管理员放行
        ToolTabsChild child = tabsChildMapper.selectById(id);
        if (child == null) {
            return false;
        }
        if (!LoginHelper.isAdmin() && !LoginHelper.getUserIdStr().equals(child.getCreateBy())) {
            throw new ServiceException("无权删除他人选项卡子项");
        }
        return tabsChildMapper.deleteById(id) > 0;
    }
}

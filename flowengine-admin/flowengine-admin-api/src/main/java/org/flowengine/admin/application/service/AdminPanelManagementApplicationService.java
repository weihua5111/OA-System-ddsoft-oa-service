package org.flowengine.admin.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.entity.AdminPanelManagement;
import org.flowengine.admin.infrastructure.mapper.AdminPanelManagementMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminPanelManagementApplicationService {

    private final AdminPanelManagementMapper panelManagementMapper;

    public List<AdminPanelManagement> list(String name, String type, String userName) {
        LambdaQueryWrapper<AdminPanelManagement> w = Wrappers.lambdaQuery();
        if (name != null && !name.isBlank()) {
            w.like(AdminPanelManagement::getName, name);
        }
        if (type != null && !type.isBlank()) {
            w.eq(AdminPanelManagement::getType, type);
        }
        if (userName != null && !userName.isBlank()) {
            w.eq(AdminPanelManagement::getUserName, userName);
        }
        w.orderByDesc(AdminPanelManagement::getCreateTime);
        return panelManagementMapper.selectList(w);
    }

    public AdminPanelManagement getById(String id) {
        return panelManagementMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public AdminPanelManagement save(AdminPanelManagement panel, String userId) {
        LocalDateTime now = LocalDateTime.now();
        if (panel.getId() == null || panel.getId().isBlank()) {
            panel.setCreateBy(userId);
            panel.setCreateTime(now);
            panel.setUpdateBy(userId);
            panel.setUpdateTime(now);
            if (panel.getDelFlag() == null) {
                panel.setDelFlag("0");
            }
            panelManagementMapper.insert(panel);
        } else {
            panel.setUpdateBy(userId);
            panel.setUpdateTime(now);
            panelManagementMapper.updateById(panel);
        }
        return panel;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String id) {
        return panelManagementMapper.deleteById(id) > 0;
    }
}

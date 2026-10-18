package org.flowengine.portal.application.portal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.portal.domain.dto.PortalUserLayoutSaveDTO;
import org.flowengine.portal.domain.model.entity.PortalUserLayout;
import org.flowengine.portal.domain.vo.HomePanelDataVO;
import org.flowengine.portal.domain.vo.PanelItemVO;
import org.flowengine.portal.domain.vo.PortalPanelVO;
import org.flowengine.portal.domain.vo.PortalUserLayoutVO;
import org.flowengine.portal.infrastructure.portal.mapper.PortalPanelMapper;
import org.flowengine.portal.infrastructure.portal.mapper.PortalUserLayoutMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户面板布局应用服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PortalUserLayoutApplicationService {

    private final PortalUserLayoutMapper layoutMapper;
    private final PortalPanelMapper panelMapper;
    private final PortalPanelApplicationService panelService;
    private final ObjectMapper objectMapper;

    /**
     * 获取用户首页布局数据
     */
    public HomePanelDataVO getHomePanelData(Long userId, String layoutType) {
        HomePanelDataVO vo = new HomePanelDataVO();

        // 查询用户布局
        LambdaQueryWrapper<PortalUserLayout> w = Wrappers.lambdaQuery();
        w.eq(PortalUserLayout::getDelFlag, "0")
         .eq(PortalUserLayout::getUserId, userId)
         .eq(layoutType != null, PortalUserLayout::getLayoutType, layoutType)
         .eq(PortalUserLayout::getIsDefault, "1");
        PortalUserLayout layout = layoutMapper.selectOne(w);

        if (layout != null) {
            vo.setLayout(convertToVO(layout));
            vo.setPanels(parseLayoutConfig(layout.getLayoutConfig()));
        } else {
            // 使用默认布局
            vo.setLayout(null);
            vo.setPanels(getDefaultPanels());
        }

        return vo;
    }

    /**
     * 查询用户所有布局
     */
    public List<PortalUserLayoutVO> listByUser(Long userId) {
        LambdaQueryWrapper<PortalUserLayout> w = Wrappers.lambdaQuery();
        w.eq(PortalUserLayout::getDelFlag, "0")
         .eq(PortalUserLayout::getUserId, userId)
         .orderByDesc(PortalUserLayout::getIsDefault)
         .orderByAsc(PortalUserLayout::getSortNo);
        List<PortalUserLayout> layouts = layoutMapper.selectList(w);
        return convertToVOList(layouts);
    }

    /**
     * 根据ID查询
     */
    public PortalUserLayoutVO getById(String id) {
        PortalUserLayout layout = layoutMapper.selectById(id);
        return layout != null ? convertToVO(layout) : null;
    }

    /**
     * 保存用户布局
     */
    @Transactional(rollbackFor = Exception.class)
    public void save(PortalUserLayoutSaveDTO dto) {
        PortalUserLayout layout = new PortalUserLayout();
        layout.setId(dto.getId());
        layout.setUserId(dto.getUserId());
        layout.setLayoutName(dto.getLayoutName());
        layout.setLayoutType(dto.getLayoutType());
        layout.setLayoutConfig(dto.getLayoutConfig());
        layout.setIsDefault(dto.getIsDefault());
        layout.setStatus(dto.getStatus());
        layout.setSortNo(dto.getSortNo());
        layout.setRemark(dto.getRemark());
        layout.setDelFlag("0");

        if ("1".equals(dto.getIsDefault())) {
            // 取消其他默认布局
            clearDefaultLayout(dto.getUserId(), dto.getLayoutType());
        }

        if (layout.getId() == null || layout.getId().isEmpty()) {
            layoutMapper.insert(layout);
        } else {
            layoutMapper.updateById(layout);
        }
    }

    /**
     * 删除布局
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(String id, Long currentUserId) {
        // R2-F-15：个人布局删除校验归属，仅本人或管理员
        PortalUserLayout layout = layoutMapper.selectById(id);
        if (layout == null) {
            throw new ServiceException("布局不存在");
        }
        if (!LoginHelper.isAdmin() && !currentUserId.equals(layout.getUserId())) {
            throw new ServiceException("无权删除他人布局");
        }
        layoutMapper.deleteById(id);
    }

    /**
     * 设置默认布局
     */
    @Transactional(rollbackFor = Exception.class)
    public void setDefault(String id, Long userId, String layoutType) {
        clearDefaultLayout(userId, layoutType);

        PortalUserLayout layout = layoutMapper.selectById(id);
        if (layout != null) {
            // R2-F-15：仅本人布局可设为默认（userId 已由 Controller 强制为登录态）
            if (!LoginHelper.isAdmin() && !userId.equals(layout.getUserId())) {
                throw new ServiceException("无权设置他人布局为默认");
            }
            layout.setIsDefault("1");
            layoutMapper.updateById(layout);
        }
    }

    /**
     * 保存面板布局（快速保存）
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveLayoutConfig(Long userId, String layoutType, String layoutConfig) {
        // 查询现有默认布局
        LambdaQueryWrapper<PortalUserLayout> w = Wrappers.lambdaQuery();
        w.eq(PortalUserLayout::getDelFlag, "0")
         .eq(PortalUserLayout::getUserId, userId)
         .eq(PortalUserLayout::getLayoutType, layoutType)
         .eq(PortalUserLayout::getIsDefault, "1");
        PortalUserLayout layout = layoutMapper.selectOne(w);

        if (layout != null) {
            layout.setLayoutConfig(layoutConfig);
            layoutMapper.updateById(layout);
        } else {
            // 创建新布局
            PortalUserLayout newLayout = new PortalUserLayout();
            newLayout.setId(null);
            newLayout.setUserId(userId);
            newLayout.setLayoutName("默认布局");
            newLayout.setLayoutType(layoutType);
            newLayout.setLayoutConfig(layoutConfig);
            newLayout.setIsDefault("1");
            newLayout.setStatus("1");
            newLayout.setSortNo(1);
            newLayout.setDelFlag("0");
            layoutMapper.insert(newLayout);
        }
    }

    /**
     * 初始化用户默认布局
     */
    @Transactional(rollbackFor = Exception.class)
    public void initUserLayout(Long userId) {
        LambdaQueryWrapper<PortalUserLayout> w = Wrappers.lambdaQuery();
        w.eq(PortalUserLayout::getDelFlag, "0")
         .eq(PortalUserLayout::getUserId, userId)
         .eq(PortalUserLayout::getLayoutType, "home");
        long count = layoutMapper.selectCount(w);

        if (count == 0) {
            PortalUserLayout layout = new PortalUserLayout();
            layout.setUserId(userId);
            layout.setLayoutName("默认布局");
            layout.setLayoutType("home");
            layout.setLayoutConfig(getDefaultLayoutConfig());
            layout.setIsDefault("1");
            layout.setStatus("1");
            layout.setSortNo(1);
            layout.setDelFlag("0");
            layoutMapper.insert(layout);
            log.info("Initialized default layout for user: {}", userId);
        }
    }

    private void clearDefaultLayout(Long userId, String layoutType) {
        LambdaQueryWrapper<PortalUserLayout> w = Wrappers.lambdaQuery();
        w.eq(PortalUserLayout::getDelFlag, "0")
         .eq(PortalUserLayout::getUserId, userId)
         .eq(layoutType != null, PortalUserLayout::getLayoutType, layoutType)
         .eq(PortalUserLayout::getIsDefault, "1");
        List<PortalUserLayout> layouts = layoutMapper.selectList(w);
        for (PortalUserLayout layout : layouts) {
            layout.setIsDefault("0");
            layoutMapper.updateById(layout);
        }
    }

    private List<PanelItemVO> parseLayoutConfig(String configJson) {
        if (configJson == null || configJson.isEmpty()) {
            return getDefaultPanels();
        }
        try {
            return objectMapper.readValue(configJson, new TypeReference<List<PanelItemVO>>() {});
        } catch (JsonProcessingException e) {
            log.error("Parse layout config failed", e);
            return getDefaultPanels();
        }
    }

    private List<PanelItemVO> getDefaultPanels() {
        List<PanelItemVO> defaultPanels = new ArrayList<>();
        int sort = 1;

        defaultPanels.add(createPanelItem("checking_in", "打卡面板", "portal/PanelCheckingIn", sort++, 12, 300));
        defaultPanels.add(createPanelItem("quick_entry", "快捷入口", "portal/PanelQuickEntry", sort++, 12, 150));
        defaultPanels.add(createPanelItem("weather", "天气面板", "portal/PanelWeather", sort++, 6, 200));
        defaultPanels.add(createPanelItem("calendar", "日历面板", "portal/PanelCalendar", sort++, 6, 400));
        defaultPanels.add(createPanelItem("app_carousel", "应用面板", "portal/PanelAppCarousel", sort++, 12, 200));
        defaultPanels.add(createPanelItem("todo_list", "待办任务", "portal/PanelTodoList", sort++, 12, 350));
        defaultPanels.add(createPanelItem("notice", "通知公告", "portal/PanelNotice", sort++, 12, 300));

        return defaultPanels;
    }

    private PanelItemVO createPanelItem(String code, String name, String component, int sort, int span, int height) {
        PanelItemVO item = new PanelItemVO();
        item.setInstanceId(code + "_" + System.currentTimeMillis());
        item.setPanelCode(code);
        item.setPanelName(name);
        item.setComponentPath(component);
        item.setSort(sort);
        item.setSpan(span);
        item.setHeight(height);
        item.setCollapsed(false);
        item.setRefreshing(false);
        return item;
    }

    private String getDefaultLayoutConfig() {
        try {
            return objectMapper.writeValueAsString(getDefaultPanels());
        } catch (JsonProcessingException e) {
            log.error("Serialize default layout config failed", e);
            return "[]";
        }
    }

    private PortalUserLayoutVO convertToVO(PortalUserLayout layout) {
        PortalUserLayoutVO vo = new PortalUserLayoutVO();
        vo.setId(layout.getId());
        vo.setUserId(layout.getUserId());
        vo.setLayoutName(layout.getLayoutName());
        vo.setLayoutType(layout.getLayoutType());
        vo.setLayoutConfig(layout.getLayoutConfig());
        vo.setIsDefault(layout.getIsDefault());
        vo.setStatus(layout.getStatus());
        vo.setSortNo(layout.getSortNo());
        vo.setRemark(layout.getRemark());
        vo.setCreateTime(layout.getCreateTime());
        vo.setUpdateTime(layout.getUpdateTime());
        return vo;
    }

    private List<PortalUserLayoutVO> convertToVOList(List<PortalUserLayout> layouts) {
        return layouts.stream().map(this::convertToVO).toList();
    }
}

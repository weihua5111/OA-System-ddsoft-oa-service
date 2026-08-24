package org.flowengine.app.web.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONWriter;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.NewtabAppLayoutBo;
import org.flowengine.app.web.domain.entity.NewtabAppLayout;
import org.flowengine.app.web.domain.vo.NewtabAppLayoutAllVo;
import org.flowengine.app.web.domain.vo.NewtabAppLayoutVo;
import org.flowengine.app.web.mapper.NewtabAppLayoutMapper;
import org.flowengine.app.web.service.INewtabAppLayoutService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 新标签页应用布局Service实现
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class NewtabAppLayoutServiceImpl extends ServiceImpl<NewtabAppLayoutMapper, NewtabAppLayout>
        implements INewtabAppLayoutService {

    /** 允许的区域标识 */
    private static final Set<String> ALLOWED_ZONES = Set.of(
            "app", "dock", "sidebar-top", "sidebar-bottom", "topbar-left", "topbar-right"
    );

    @Override
    public NewtabAppLayoutAllVo getAllLayout(Long userId) {
        if (userId == null) {
            return new NewtabAppLayoutAllVo();
        }

        LambdaQueryWrapper<NewtabAppLayout> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabAppLayout::getUserId, userId);
        List<NewtabAppLayout> layouts = baseMapper.selectList(wrapper);

        NewtabAppLayoutAllVo result = new NewtabAppLayoutAllVo();

        // 初始化所有区域为空列表
        result.setApp(new ArrayList<>());
        result.setDock(new ArrayList<>());
        result.setSidebarTop(new ArrayList<>());
        result.setSidebarBottom(new ArrayList<>());
        result.setTopbarLeft(new ArrayList<>());
        result.setTopbarRight(new ArrayList<>());

        // 填充已有数据
        for (NewtabAppLayout layout : layouts) {
            String zone = layout.getZone();
            if (StrUtil.isBlank(layout.getLayoutData())) {
                continue;
            }

            try {
                List<Map<String, Object>> data = JSON.parseObject(layout.getLayoutData(),
                    new com.alibaba.fastjson2.TypeReference<List<Map<String, Object>>>(){});
                switch (zone) {
                    case "app" -> result.setApp(data);
                    case "dock" -> result.setDock(data);
                    case "sidebar-top" -> result.setSidebarTop(data);
                    case "sidebar-bottom" -> result.setSidebarBottom(data);
                    case "topbar-left" -> result.setTopbarLeft(data);
                    case "topbar-right" -> result.setTopbarRight(data);
                }
            } catch (Exception e) {
                log.warn("解析布局数据失败: zone={}, error={}", zone, e.getMessage());
            }
        }

        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateZoneLayout(Long userId, String zone, List<Map<String, Object>> layoutData) {
        if (userId == null || !ALLOWED_ZONES.contains(zone)) {
            return false;
        }

        String jsonData = JSON.toJSONString(layoutData);

        LambdaQueryWrapper<NewtabAppLayout> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(NewtabAppLayout::getUserId, userId)
                .eq(NewtabAppLayout::getZone, zone);

        NewtabAppLayout existing = baseMapper.selectOne(queryWrapper);

        if (existing != null) {
            // 更新
            LambdaUpdateWrapper<NewtabAppLayout> updateWrapper = new LambdaUpdateWrapper<>();
            updateWrapper.eq(NewtabAppLayout::getUserId, userId)
                    .eq(NewtabAppLayout::getZone, zone)
                    .set(NewtabAppLayout::getLayoutData, jsonData)
                    .set(NewtabAppLayout::getUpdateTime, LocalDateTime.now());
            return baseMapper.update(null, updateWrapper) > 0;
        } else {
            // 新增
            NewtabAppLayout newLayout = new NewtabAppLayout();
            newLayout.setUserId(userId);
            newLayout.setZone(zone);
            newLayout.setLayoutData(jsonData);
            newLayout.setUpdateTime(LocalDateTime.now());
            return baseMapper.insert(newLayout) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateAllLayout(Long userId, Map<String, List<Map<String, Object>>> allZones) {
        if (userId == null || CollUtil.isEmpty(allZones)) {
            return false;
        }

        for (Map.Entry<String, List<Map<String, Object>>> entry : allZones.entrySet()) {
            String zone = entry.getKey();
            if (!ALLOWED_ZONES.contains(zone)) {
                continue;
            }
            List<Map<String, Object>> layoutData = entry.getValue();
            updateZoneLayout(userId, zone, layoutData != null ? layoutData : new ArrayList<>());
        }

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean clearZoneLayout(Long userId, String zone) {
        if (userId == null || !ALLOWED_ZONES.contains(zone)) {
            return false;
        }

        return updateZoneLayout(userId, zone, new ArrayList<>());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean clearAllLayout(Long userId) {
        if (userId == null) {
            return false;
        }

        LambdaQueryWrapper<NewtabAppLayout> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabAppLayout::getUserId, userId);
        return baseMapper.delete(wrapper) > 0;
    }

    @Override
    public NewtabAppLayoutVo getZoneLayout(Long userId, String zone) {
        if (userId == null || !ALLOWED_ZONES.contains(zone)) {
            return null;
        }

        LambdaQueryWrapper<NewtabAppLayout> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabAppLayout::getUserId, userId)
                .eq(NewtabAppLayout::getZone, zone);
        NewtabAppLayout layout = baseMapper.selectOne(wrapper);

        if (layout == null) {
            return null;
        }

        NewtabAppLayoutVo vo = new NewtabAppLayoutVo();
        vo.setId(layout.getId());
        vo.setUserId(layout.getUserId());
        vo.setZone(layout.getZone());

        if (StrUtil.isNotBlank(layout.getLayoutData())) {
            try {
                vo.setLayoutData(JSON.parseObject(layout.getLayoutData(),
                    new com.alibaba.fastjson2.TypeReference<List<Map<String, Object>>>(){}));
            } catch (Exception e) {
                vo.setLayoutData(new ArrayList<>());
            }
        } else {
            vo.setLayoutData(new ArrayList<>());
        }

        return vo;
    }
}

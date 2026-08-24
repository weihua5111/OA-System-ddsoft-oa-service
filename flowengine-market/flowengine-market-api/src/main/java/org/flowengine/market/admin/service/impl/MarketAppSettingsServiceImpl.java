package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.MarketAppSettingsBo;
import org.flowengine.market.admin.domain.entity.MarketAppSettings;
import org.flowengine.market.admin.mapper.MarketAppSettingsMapper;
import org.flowengine.market.admin.service.IMarketAppSettingsService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 应用市场设置 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketAppSettingsServiceImpl implements IMarketAppSettingsService {

    private final MarketAppSettingsMapper mapper;

    @Override
    public IPage<MarketAppSettings> queryPageList(MarketAppSettingsBo bo) {
        LambdaQueryWrapper<MarketAppSettings> wrapper = new LambdaQueryWrapper<>();
        if (bo.getName() != null && !bo.getName().isBlank()) {
            wrapper.like(MarketAppSettings::getName, bo.getName());
        }
        if (bo.getMarketType() != null && !bo.getMarketType().isBlank()) {
            wrapper.eq(MarketAppSettings::getMarketType, bo.getMarketType());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(MarketAppSettings::getStatus, bo.getStatus());
        }
        wrapper.orderByDesc(MarketAppSettings::getCreateTime);
        Page<MarketAppSettings> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public MarketAppSettings getById(String id) {
        return mapper.selectById(id);
    }

    @Override
    public Boolean insert(MarketAppSettingsBo bo) {
        MarketAppSettings entity = new MarketAppSettings();
        entity.setName(bo.getName());
        entity.setLogo(bo.getLogo());
        entity.setDescription(bo.getDescription());
        entity.setMarketType(bo.getMarketType());
        entity.setMarketMenu(bo.getMarketMenu());
        entity.setCarousel1(bo.getCarousel1());
        entity.setCarousel2(bo.getCarousel2());
        entity.setCarousel3(bo.getCarousel3());
        entity.setCarousel4(bo.getCarousel4());
        entity.setFormSettingType(bo.getFormSettingType());
        entity.setSelectedForm(bo.getSelectedForm());
        entity.setFormCarousel1(bo.getFormCarousel1());
        entity.setFormCarousel2(bo.getFormCarousel2());
        entity.setProcessSettingType(bo.getProcessSettingType());
        entity.setSelectedProcess(bo.getSelectedProcess());
        entity.setProcessCarousel1(bo.getProcessCarousel1());
        entity.setProcessCarousel2(bo.getProcessCarousel2());
        entity.setIsFreeLogin(bo.getIsFreeLogin());
        entity.setStatus(bo.getStatus());
        entity.setSort(bo.getSort());
        entity.setCreateBy(getUsername());
        return mapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(MarketAppSettingsBo bo) {
        MarketAppSettings entity = mapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setName(bo.getName());
        entity.setLogo(bo.getLogo());
        entity.setDescription(bo.getDescription());
        entity.setMarketType(bo.getMarketType());
        entity.setMarketMenu(bo.getMarketMenu());
        entity.setCarousel1(bo.getCarousel1());
        entity.setCarousel2(bo.getCarousel2());
        entity.setCarousel3(bo.getCarousel3());
        entity.setCarousel4(bo.getCarousel4());
        entity.setFormSettingType(bo.getFormSettingType());
        entity.setSelectedForm(bo.getSelectedForm());
        entity.setFormCarousel1(bo.getFormCarousel1());
        entity.setFormCarousel2(bo.getFormCarousel2());
        entity.setProcessSettingType(bo.getProcessSettingType());
        entity.setSelectedProcess(bo.getSelectedProcess());
        entity.setProcessCarousel1(bo.getProcessCarousel1());
        entity.setProcessCarousel2(bo.getProcessCarousel2());
        entity.setIsFreeLogin(bo.getIsFreeLogin());
        entity.setStatus(bo.getStatus());
        entity.setSort(bo.getSort());
        entity.setUpdateBy(getUsername());
        return mapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return mapper.deleteById(id) > 0;
    }

    @Override
    public MarketAppSettings getActiveConfig(String marketType) {
        return mapper.selectActiveConfig(marketType);
    }

    @Override
    public Boolean publish(String id) {
        MarketAppSettings entity = mapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setStatus(1);
        entity.setUpdateBy(getUsername());
        return mapper.updateById(entity) > 0;
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}

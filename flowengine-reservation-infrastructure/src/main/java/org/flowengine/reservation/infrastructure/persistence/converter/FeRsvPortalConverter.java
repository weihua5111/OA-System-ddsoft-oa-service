package org.flowengine.reservation.infrastructure.persistence.converter;

import org.flowengine.reservation.domain.entity.FeRsvPortal;
import org.flowengine.reservation.infrastructure.persistence.FeRsvPortalPO;

/**
 * 20261009-chenweihua
 * FeRsvPortal 领域实体 ↔ 持久化对象转换器（规范 §5.3：映射落在 infrastructure 侧）。
 * 手写转换：本模块注解处理器只挂 lombok，不引 MapStruct 处理器链。
 */
public final class FeRsvPortalConverter {

    private FeRsvPortalConverter() {
    }

    public static FeRsvPortal toDomain(FeRsvPortalPO po) {
        if (po == null) {
            return null;
        }
        FeRsvPortal entity = new FeRsvPortal();
        entity.setId(po.getId());
        entity.setCode(po.getCode());
        entity.setName(po.getName());
        entity.setBizForm(po.getBizForm());
        entity.setParentId(po.getParentId());
        entity.setPortalKey(po.getPortalKey());
        entity.setSiteName(po.getSiteName());
        entity.setSiteSubtitle(po.getSiteSubtitle());
        entity.setLogoUrl(po.getLogoUrl());
        entity.setLogoDarkUrl(po.getLogoDarkUrl());
        entity.setFaviconUrl(po.getFaviconUrl());
        entity.setBrandColor(po.getBrandColor());
        entity.setAccentColor(po.getAccentColor());
        entity.setColorTokens(po.getColorTokens());
        entity.setThemeMode(po.getThemeMode());
        entity.setFontFamily(po.getFontFamily());
        entity.setRadiusStyle(po.getRadiusStyle());
        entity.setDensity(po.getDensity());
        entity.setLoginBgUrl(po.getLoginBgUrl());
        entity.setLoginDisplayMode(po.getLoginDisplayMode());
        entity.setWelcomeText(po.getWelcomeText());
        entity.setTermsText(po.getTermsText());
        entity.setShowPowerBy(po.getShowPowerBy());
        entity.setHeroTitle(po.getHeroTitle());
        entity.setHeroSubtitle(po.getHeroSubtitle());
        entity.setBannerUrls(po.getBannerUrls());
        entity.setNoticeText(po.getNoticeText());
        entity.setQuickEntries(po.getQuickEntries());
        entity.setLayoutBlocks(po.getLayoutBlocks());
        entity.setNavLabels(po.getNavLabels());
        entity.setActionLabels(po.getActionLabels());
        entity.setStatusLabels(po.getStatusLabels());
        entity.setNotifySenderName(po.getNotifySenderName());
        entity.setNotifyFooter(po.getNotifyFooter());
        entity.setSmsSign(po.getSmsSign());
        entity.setFeatureFlags(po.getFeatureFlags());
        entity.setDefaultConfig(po.getDefaultConfig());
        entity.setStatus(po.getStatus());
        entity.setRemark(po.getRemark());
        entity.setDelFlag(po.getDelFlag());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    public static FeRsvPortalPO toPO(FeRsvPortal entity) {
        if (entity == null) {
            return null;
        }
        FeRsvPortalPO po = new FeRsvPortalPO();
        po.setId(entity.getId());
        po.setCode(entity.getCode());
        po.setName(entity.getName());
        po.setBizForm(entity.getBizForm());
        po.setParentId(entity.getParentId());
        po.setPortalKey(entity.getPortalKey());
        po.setSiteName(entity.getSiteName());
        po.setSiteSubtitle(entity.getSiteSubtitle());
        po.setLogoUrl(entity.getLogoUrl());
        po.setLogoDarkUrl(entity.getLogoDarkUrl());
        po.setFaviconUrl(entity.getFaviconUrl());
        po.setBrandColor(entity.getBrandColor());
        po.setAccentColor(entity.getAccentColor());
        po.setColorTokens(entity.getColorTokens());
        po.setThemeMode(entity.getThemeMode());
        po.setFontFamily(entity.getFontFamily());
        po.setRadiusStyle(entity.getRadiusStyle());
        po.setDensity(entity.getDensity());
        po.setLoginBgUrl(entity.getLoginBgUrl());
        po.setLoginDisplayMode(entity.getLoginDisplayMode());
        po.setWelcomeText(entity.getWelcomeText());
        po.setTermsText(entity.getTermsText());
        po.setShowPowerBy(entity.getShowPowerBy());
        po.setHeroTitle(entity.getHeroTitle());
        po.setHeroSubtitle(entity.getHeroSubtitle());
        po.setBannerUrls(entity.getBannerUrls());
        po.setNoticeText(entity.getNoticeText());
        po.setQuickEntries(entity.getQuickEntries());
        po.setLayoutBlocks(entity.getLayoutBlocks());
        po.setNavLabels(entity.getNavLabels());
        po.setActionLabels(entity.getActionLabels());
        po.setStatusLabels(entity.getStatusLabels());
        po.setNotifySenderName(entity.getNotifySenderName());
        po.setNotifyFooter(entity.getNotifyFooter());
        po.setSmsSign(entity.getSmsSign());
        po.setFeatureFlags(entity.getFeatureFlags());
        po.setDefaultConfig(entity.getDefaultConfig());
        po.setStatus(entity.getStatus());
        po.setRemark(entity.getRemark());
        po.setDelFlag(entity.getDelFlag());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }
}

package org.flowengine.configuration.infrastructure.configuration.persistence.converter;

import org.flowengine.configuration.infrastructure.configuration.persistence.SystemConfigPO;
import org.flowengine.configuration.domain.model.configuration.entity.SystemConfig;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** SystemConfig 领域实体 ↔ 持久化对象转换器（M4 configuration 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class SystemConfigConverter {

    private SystemConfigConverter() {
    }

    public static SystemConfig toDomain(SystemConfigPO po) {
        if (po == null) {
            return null;
        }
        SystemConfig entity = new SystemConfig();
        entity.setId(po.getId());
        entity.setFontSize(po.getFontSize());
        entity.setMenuCss(po.getMenuCss());
        entity.setMenuWidth(po.getMenuWidth());
        entity.setCollapseIcon(po.getCollapseIcon());
        entity.setMenuAddress(po.getMenuAddress());
        entity.setMenuAddressMargin(po.getMenuAddressMargin());
        entity.setMenuAddressValue(po.getMenuAddressValue());
        entity.setMenuAddressSuffix(po.getMenuAddressSuffix());
        entity.setSystemWidth(po.getSystemWidth());
        entity.setSystemWidthValue(po.getSystemWidthValue());
        entity.setIndexBackground(po.getIndexBackground());
        entity.setIndexBackgroundValue(po.getIndexBackgroundValue());
        entity.setFlowCss(po.getFlowCss());
        entity.setWorkCss(po.getWorkCss());
        entity.setMarketServer(po.getMarketServer());
        entity.setSystemTitle(po.getSystemTitle());
        entity.setSystemTitleIcon(po.getSystemTitleIcon());
        entity.setLoginIcon(po.getLoginIcon());
        entity.setIsEnableWatermark(po.getIsEnableWatermark());
        entity.setWatermarkTransparent(po.getWatermarkTransparent());
        entity.setWatermarkShowContent(po.getWatermarkShowContent());
        entity.setIsBold(po.getIsBold());
        entity.setIsAutoConvert(po.getIsAutoConvert());
        entity.setAutoSaveSwitch(po.getAutoSaveSwitch());
        entity.setCooperateWithSwitch(po.getCooperateWithSwitch());
        entity.setImWebsocketEnabled(po.getImWebsocketEnabled());
        entity.setMaxConcurrentLogins(po.getMaxConcurrentLogins());
        entity.setContentWith(po.getContentWith());
        entity.setContentWithBackground(po.getContentWithBackground());
        entity.setContentWithBackgroundValue(po.getContentWithBackgroundValue());
        entity.setLabelMode(po.getLabelMode());
        entity.setMessagPushType(po.getMessagPushType());
        entity.setMessagPushKey(po.getMessagPushKey());
        entity.setMessagPushSecret(po.getMessagPushSecret());
        entity.setSmsSwitch(po.getSmsSwitch());
        entity.setSmsPlatform(po.getSmsPlatform());
        entity.setSmsAccount(po.getSmsAccount());
        entity.setSmsPassword(po.getSmsPassword());
        entity.setSmsSignature(po.getSmsSignature());
        entity.setUseSmsMemberList(po.getUseSmsMemberList());
        entity.setBootPageSwitchList(po.getBootPageSwitchList());
        entity.setPreviewIp(po.getPreviewIp());
        entity.setPreviewPost(po.getPreviewPost());
        entity.setPreviewSource(po.getPreviewSource());
        entity.setWebsocketUrl(po.getWebsocketUrl());
        entity.setAutoSave(po.getAutoSave());
        entity.setCard(po.getCard());
        entity.setIndexWith(po.getIndexWith());
        entity.setHeadWith(po.getHeadWith());
        entity.setFlowWith(po.getFlowWith());
        entity.setFormWith(po.getFormWith());
        entity.setPublicFileWith(po.getPublicFileWith());
        entity.setRelatedDataWith(po.getRelatedDataWith());
        entity.setOpinionWith(po.getOpinionWith());
        entity.setPlugInWith(po.getPlugInWith());
        entity.setPlugInWithUrl(po.getPlugInWithUrl());
        entity.setPlugInWithPost(po.getPlugInWithPost());
        entity.setPlugInWithFileUrl(po.getPlugInWithFileUrl());
        entity.setPerview(po.getPerview());
        entity.setPerviewUrl(po.getPerviewUrl());
        entity.setPerviewPost(po.getPerviewPost());
        entity.setPerviewFileUrl(po.getPerviewFileUrl());
        entity.setAppid(po.getAppid());
        entity.setAppkey(po.getAppkey());
        entity.setDownloadHost(po.getDownloadHost());
        entity.setDomain(po.getDomain());
        entity.setModifier(po.getModifier());
        entity.setFileServerFlag(po.getFileServerFlag());
        entity.setFileServerIp(po.getFileServerIp());
        entity.setFileServerPort(po.getFileServerPort());
        entity.setFileServerRouteOne(po.getFileServerRouteOne());
        entity.setFileServerRouteTwo(po.getFileServerRouteTwo());
        entity.setFileServerRouteThree(po.getFileServerRouteThree());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
        return entity;
    }

    public static SystemConfigPO toPO(SystemConfig entity) {
        if (entity == null) {
            return null;
        }
        SystemConfigPO po = new SystemConfigPO();
        po.setId(entity.getId());
        po.setFontSize(entity.getFontSize());
        po.setMenuCss(entity.getMenuCss());
        po.setMenuWidth(entity.getMenuWidth());
        po.setCollapseIcon(entity.getCollapseIcon());
        po.setMenuAddress(entity.getMenuAddress());
        po.setMenuAddressMargin(entity.getMenuAddressMargin());
        po.setMenuAddressValue(entity.getMenuAddressValue());
        po.setMenuAddressSuffix(entity.getMenuAddressSuffix());
        po.setSystemWidth(entity.getSystemWidth());
        po.setSystemWidthValue(entity.getSystemWidthValue());
        po.setIndexBackground(entity.getIndexBackground());
        po.setIndexBackgroundValue(entity.getIndexBackgroundValue());
        po.setFlowCss(entity.getFlowCss());
        po.setWorkCss(entity.getWorkCss());
        po.setMarketServer(entity.getMarketServer());
        po.setSystemTitle(entity.getSystemTitle());
        po.setSystemTitleIcon(entity.getSystemTitleIcon());
        po.setLoginIcon(entity.getLoginIcon());
        po.setIsEnableWatermark(entity.getIsEnableWatermark());
        po.setWatermarkTransparent(entity.getWatermarkTransparent());
        po.setWatermarkShowContent(entity.getWatermarkShowContent());
        po.setIsBold(entity.getIsBold());
        po.setIsAutoConvert(entity.getIsAutoConvert());
        po.setAutoSaveSwitch(entity.getAutoSaveSwitch());
        po.setCooperateWithSwitch(entity.getCooperateWithSwitch());
        po.setImWebsocketEnabled(entity.getImWebsocketEnabled());
        po.setMaxConcurrentLogins(entity.getMaxConcurrentLogins());
        po.setContentWith(entity.getContentWith());
        po.setContentWithBackground(entity.getContentWithBackground());
        po.setContentWithBackgroundValue(entity.getContentWithBackgroundValue());
        po.setLabelMode(entity.getLabelMode());
        po.setMessagPushType(entity.getMessagPushType());
        po.setMessagPushKey(entity.getMessagPushKey());
        po.setMessagPushSecret(entity.getMessagPushSecret());
        po.setSmsSwitch(entity.getSmsSwitch());
        po.setSmsPlatform(entity.getSmsPlatform());
        po.setSmsAccount(entity.getSmsAccount());
        po.setSmsPassword(entity.getSmsPassword());
        po.setSmsSignature(entity.getSmsSignature());
        po.setUseSmsMemberList(entity.getUseSmsMemberList());
        po.setBootPageSwitchList(entity.getBootPageSwitchList());
        po.setPreviewIp(entity.getPreviewIp());
        po.setPreviewPost(entity.getPreviewPost());
        po.setPreviewSource(entity.getPreviewSource());
        po.setWebsocketUrl(entity.getWebsocketUrl());
        po.setAutoSave(entity.getAutoSave());
        po.setCard(entity.getCard());
        po.setIndexWith(entity.getIndexWith());
        po.setHeadWith(entity.getHeadWith());
        po.setFlowWith(entity.getFlowWith());
        po.setFormWith(entity.getFormWith());
        po.setPublicFileWith(entity.getPublicFileWith());
        po.setRelatedDataWith(entity.getRelatedDataWith());
        po.setOpinionWith(entity.getOpinionWith());
        po.setPlugInWith(entity.getPlugInWith());
        po.setPlugInWithUrl(entity.getPlugInWithUrl());
        po.setPlugInWithPost(entity.getPlugInWithPost());
        po.setPlugInWithFileUrl(entity.getPlugInWithFileUrl());
        po.setPerview(entity.getPerview());
        po.setPerviewUrl(entity.getPerviewUrl());
        po.setPerviewPost(entity.getPerviewPost());
        po.setPerviewFileUrl(entity.getPerviewFileUrl());
        po.setAppid(entity.getAppid());
        po.setAppkey(entity.getAppkey());
        po.setDownloadHost(entity.getDownloadHost());
        po.setDomain(entity.getDomain());
        po.setModifier(entity.getModifier());
        po.setFileServerFlag(entity.getFileServerFlag());
        po.setFileServerIp(entity.getFileServerIp());
        po.setFileServerPort(entity.getFileServerPort());
        po.setFileServerRouteOne(entity.getFileServerRouteOne());
        po.setFileServerRouteTwo(entity.getFileServerRouteTwo());
        po.setFileServerRouteThree(entity.getFileServerRouteThree());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantCode(entity.getTenantCode());
        return po;
    }

    /** 落库回填：主键 AUTO 回填与填充策略原先直接作用于实体实例，重挂钩 PO 后逐字段回填保持「save 后即读」语义。 */
    public static void copyBackToDomain(SystemConfigPO po, SystemConfig entity) {
        if (po == null || entity == null) {
            return;
        }
        entity.setId(po.getId());
        entity.setFontSize(po.getFontSize());
        entity.setMenuCss(po.getMenuCss());
        entity.setMenuWidth(po.getMenuWidth());
        entity.setCollapseIcon(po.getCollapseIcon());
        entity.setMenuAddress(po.getMenuAddress());
        entity.setMenuAddressMargin(po.getMenuAddressMargin());
        entity.setMenuAddressValue(po.getMenuAddressValue());
        entity.setMenuAddressSuffix(po.getMenuAddressSuffix());
        entity.setSystemWidth(po.getSystemWidth());
        entity.setSystemWidthValue(po.getSystemWidthValue());
        entity.setIndexBackground(po.getIndexBackground());
        entity.setIndexBackgroundValue(po.getIndexBackgroundValue());
        entity.setFlowCss(po.getFlowCss());
        entity.setWorkCss(po.getWorkCss());
        entity.setMarketServer(po.getMarketServer());
        entity.setSystemTitle(po.getSystemTitle());
        entity.setSystemTitleIcon(po.getSystemTitleIcon());
        entity.setLoginIcon(po.getLoginIcon());
        entity.setIsEnableWatermark(po.getIsEnableWatermark());
        entity.setWatermarkTransparent(po.getWatermarkTransparent());
        entity.setWatermarkShowContent(po.getWatermarkShowContent());
        entity.setIsBold(po.getIsBold());
        entity.setIsAutoConvert(po.getIsAutoConvert());
        entity.setAutoSaveSwitch(po.getAutoSaveSwitch());
        entity.setCooperateWithSwitch(po.getCooperateWithSwitch());
        entity.setImWebsocketEnabled(po.getImWebsocketEnabled());
        entity.setMaxConcurrentLogins(po.getMaxConcurrentLogins());
        entity.setContentWith(po.getContentWith());
        entity.setContentWithBackground(po.getContentWithBackground());
        entity.setContentWithBackgroundValue(po.getContentWithBackgroundValue());
        entity.setLabelMode(po.getLabelMode());
        entity.setMessagPushType(po.getMessagPushType());
        entity.setMessagPushKey(po.getMessagPushKey());
        entity.setMessagPushSecret(po.getMessagPushSecret());
        entity.setSmsSwitch(po.getSmsSwitch());
        entity.setSmsPlatform(po.getSmsPlatform());
        entity.setSmsAccount(po.getSmsAccount());
        entity.setSmsPassword(po.getSmsPassword());
        entity.setSmsSignature(po.getSmsSignature());
        entity.setUseSmsMemberList(po.getUseSmsMemberList());
        entity.setBootPageSwitchList(po.getBootPageSwitchList());
        entity.setPreviewIp(po.getPreviewIp());
        entity.setPreviewPost(po.getPreviewPost());
        entity.setPreviewSource(po.getPreviewSource());
        entity.setWebsocketUrl(po.getWebsocketUrl());
        entity.setAutoSave(po.getAutoSave());
        entity.setCard(po.getCard());
        entity.setIndexWith(po.getIndexWith());
        entity.setHeadWith(po.getHeadWith());
        entity.setFlowWith(po.getFlowWith());
        entity.setFormWith(po.getFormWith());
        entity.setPublicFileWith(po.getPublicFileWith());
        entity.setRelatedDataWith(po.getRelatedDataWith());
        entity.setOpinionWith(po.getOpinionWith());
        entity.setPlugInWith(po.getPlugInWith());
        entity.setPlugInWithUrl(po.getPlugInWithUrl());
        entity.setPlugInWithPost(po.getPlugInWithPost());
        entity.setPlugInWithFileUrl(po.getPlugInWithFileUrl());
        entity.setPerview(po.getPerview());
        entity.setPerviewUrl(po.getPerviewUrl());
        entity.setPerviewPost(po.getPerviewPost());
        entity.setPerviewFileUrl(po.getPerviewFileUrl());
        entity.setAppid(po.getAppid());
        entity.setAppkey(po.getAppkey());
        entity.setDownloadHost(po.getDownloadHost());
        entity.setDomain(po.getDomain());
        entity.setModifier(po.getModifier());
        entity.setFileServerFlag(po.getFileServerFlag());
        entity.setFileServerIp(po.getFileServerIp());
        entity.setFileServerPort(po.getFileServerPort());
        entity.setFileServerRouteOne(po.getFileServerRouteOne());
        entity.setFileServerRouteTwo(po.getFileServerRouteTwo());
        entity.setFileServerRouteThree(po.getFileServerRouteThree());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
    }

    /** 列表转换保持可变 ArrayList，null 列表返回空列表（口径与 pm P1 转换器一致）。 */
    public static List<SystemConfig> toDomainList(List<SystemConfigPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(SystemConfigConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}

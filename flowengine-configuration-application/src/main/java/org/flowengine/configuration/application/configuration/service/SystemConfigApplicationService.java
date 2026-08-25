package org.flowengine.configuration.application.configuration.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.configuration.application.configuration.dto.*;
import org.flowengine.configuration.domain.model.configuration.entity.*;
import org.flowengine.configuration.domain.model.configuration.repository.SystemConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 20260328-陈伟华-系统配置应用服务
 * 封装系统配置相关的业务用例
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemConfigApplicationService {

    private final SystemConfigRepository repository;

    private final ObjectMapper objectMapper;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ==================== 系统配置操作 ====================

    /**
     * 20260328-陈伟华-查询系统配置
     */
    public SystemConfigVO findConfig() {
        List<SystemConfig> configs = repository.findAll(null);
        if (configs.isEmpty()) {
            return null;
        }
        SystemConfigVO vo = convertToVO(configs.get(0));
        // 样式相关菜单需要自定义皮肤列表，一并返回
        vo.setCssSettinList(repository.findCssSettings().stream()
                .map(this::convertCssSettingToVO)
                .toList());
        return vo;
    }

    /**
     * 20260328-陈伟华-更新系统配置
     * 20260527-新增流程详情界面配置字段（对齐trunk前端 process-setting.vue）
     */
    @Transactional
    public boolean updateConfig(SystemConfigVO vo, String userId) {
        SystemConfig config = new SystemConfig();
        config.setId(1L); // 固定ID
        config.setFontSize(vo.getFontSize());
        config.setMenuCss(vo.getMenuCss());
        config.setMenuWidth(vo.getMenuWidth());
        config.setSystemTitle(vo.getSystemTitle());
        config.setSystemTitleIcon(vo.getSystemTitleIcon());
        config.setLoginIcon(vo.getLoginIcon());
        config.setIsEnableWatermark(vo.getIsEnableWatermark());
        config.setWatermarkTransparent(vo.getWatermarkTransparent());
        config.setWatermarkShowContent(vo.getWatermarkShowContent());
        config.setAutoSaveSwitch(vo.getAutoSaveSwitch());
        config.setCooperateWithSwitch(vo.getCooperateWithSwitch());
        config.setImWebsocketEnabled(vo.getImWebsocketEnabled());
        config.setMaxConcurrentLogins(vo.getMaxConcurrentLogins());

        // ==================== 基础设置-全局样式等字段（对齐 system-setting.vue） ====================
        config.setSystemWidth(vo.getSystemWidth());
        config.setSystemWidthValue(vo.getSystemWidthValue());
        config.setIndexBackground(vo.getIndexBackground());
        config.setIndexBackgroundValue(vo.getIndexBackgroundValue());
        config.setContentWith(vo.getContentWith());
        config.setContentWithBackground(vo.getContentWithBackground());
        config.setContentWithBackgroundValue(vo.getContentWithBackgroundValue());
        config.setIsBold(vo.getIsBold());
        config.setIsAutoConvert(vo.getIsAutoConvert());
        config.setLabelMode(vo.getLabelMode());
        config.setCollapseIcon(vo.getCollapseIcon());
        config.setMenuAddress(vo.getMenuAddress());
        config.setMenuAddressMargin(vo.getMenuAddressMargin());
        config.setMenuAddressValue(vo.getMenuAddressValue());
        config.setMenuAddressSuffix(vo.getMenuAddressSuffix());
        config.setFlowCss(vo.getFlowCss());
        config.setWorkCss(vo.getWorkCss());
        config.setMarketServer(vo.getMarketServer());

        // ==================== 消息推送 / 短信 / 引导页 / 预览 / 协同 / 名片 ====================
        config.setMessagPushType(vo.getMessagPushType());
        config.setMessagPushKey(vo.getMessagPushKey());
        config.setMessagPushSecret(vo.getMessagPushSecret());
        config.setSmsSwitch(vo.getSmsSwitch());
        config.setSmsPlatform(vo.getSmsPlatform());
        config.setSmsAccount(vo.getSmsAccount());
        config.setSmsPassword(vo.getSmsPassword());
        config.setSmsSignature(vo.getSmsSignature());
        config.setUseSmsMemberList(vo.getUseSmsMemberList());
        config.setBootPageSwitchList(vo.getBootPageSwitchList());
        config.setPreviewIp(vo.getPreviewIp());
        config.setPreviewPost(vo.getPreviewPost());
        config.setPreviewSource(vo.getPreviewSource());
        config.setWebsocketUrl(vo.getWebsocketUrl());
        config.setAutoSave(vo.getAutoSave());
        config.setCard(vo.getCard());

        // 流程详情界面配置字段（对齐 process-setting.vue）
        config.setIndexWith(vo.getIndexWith());
        config.setHeadWith(vo.getHeadWith());
        config.setFlowWith(vo.getFlowWith());
        config.setFormWith(vo.getFormWith());
        config.setPublicFileWith(vo.getPublicFileWith());
        config.setRelatedDataWith(vo.getRelatedDataWith());
        config.setOpinionWith(vo.getOpinionWith());
        config.setPlugInWith(vo.getPlugInWith());
        config.setPlugInWithUrl(vo.getPlugInWithUrl());
        config.setPlugInWithPost(vo.getPlugInWithPost());
        config.setPlugInWithFileUrl(vo.getPlugInWithFileUrl());
        config.setPerview(vo.getPerview());
        config.setPerviewUrl(vo.getPerviewUrl());
        config.setPerviewPost(vo.getPerviewPost());
        config.setPerviewFileUrl(vo.getPerviewFileUrl());
        config.setAppid(vo.getAppid());
        config.setAppkey(vo.getAppkey());
        config.setDownloadHost(vo.getDownloadHost());
        config.setDomain(vo.getDomain());
        config.setModifier(vo.getModifier());
        config.setFileServerFlag(vo.getFileServerFlag());
        config.setFileServerIp(vo.getFileServerIp());
        config.setFileServerPort(vo.getFileServerPort());
        config.setFileServerRouteOne(vo.getFileServerRouteOne());
        config.setFileServerRouteTwo(vo.getFileServerRouteTwo());
        config.setFileServerRouteThree(vo.getFileServerRouteThree());

        config.setUpdateBy(userId);
        config.setUpdateTime(LocalDateTime.now());
        repository.update(config);
        return true;
    }

    // ==================== 首页设置操作 ====================

    /**
     * 20260328-陈伟华-查询首页设置
     */
    public List<IndexSettingVO> findIndexSettings() {
        return repository.findIndexSettings().stream()
                .map(this::convertIndexSettingToVO)
                .toList();
    }

    /**
     * 20260328-陈伟华-保存首页设置
     */
    @Transactional
    public boolean saveIndexSetting(IndexSettingVO vo, String userId) {
        IndexSetting setting = new IndexSetting();
        if (vo.getId() != null) {
            setting.setId(vo.getId());
        }
        setting.setLayoutType(vo.getLayoutType());
        setting.setTypeValue(vo.getTypeValue());
        setting.setContent(vo.getContent());
        setting.setThematicType(vo.getThematicType());
        setting.setThematicColumn(vo.getThematicColumn());
        setting.setThematic(vo.getThematic());
        setting.setUpdateBy(userId);
        setting.setUpdateTime(LocalDateTime.now());
        if (vo.getId() != null) {
            repository.updateIndexSetting(setting);
        } else {
            setting.setCreateBy(userId);
            setting.setCreateTime(LocalDateTime.now());
            repository.saveIndexSetting(setting);
        }
        return true;
    }

    /**
     * 20260328-陈伟华-删除首页设置
     */
    @Transactional
    public boolean deleteIndexSetting(Long id) {
        return repository.deleteIndexSetting(id);
    }

    // ==================== 个人信息操作 ====================

    /**
     * 20260328-陈伟华-获取个人信息
     */
    public PersonalInfoVO getPersonalInfo(String userId) {
        Optional<PersonalInformation> infoOpt = repository.findPersonalInfoByUserId(userId);
        return infoOpt.map(this::convertPersonalInfoToVO).orElse(null);
    }

    /**
     * 20260328-陈伟华-保存个人信息
     */
    @Transactional
    public boolean savePersonalInfo(PersonalInfoVO vo, String userId) {
        Optional<PersonalInformation> existingOpt = repository.findPersonalInfoByUserId(userId);
        PersonalInformation info;
        if (existingOpt.isPresent()) {
            info = existingOpt.get();
            info.setHomeType(vo.getHomeType());
            info.setHomeTypeValue(vo.getHomeTypeValue());
            info.setDesktopToolStyle(vo.getDesktopToolStyle());
            info.setUpdateBy(userId);
            info.setUpdateTime(LocalDateTime.now());
            repository.updatePersonalInfo(info);
        } else {
            info = new PersonalInformation();
            info.setUserId(userId);
            info.setHomeType(vo.getHomeType());
            info.setHomeTypeValue(vo.getHomeTypeValue());
            info.setDesktopToolStyle(vo.getDesktopToolStyle());
            info.setCreateBy(userId);
            info.setCreateTime(LocalDateTime.now());
            repository.savePersonalInfo(info);
        }
        return true;
    }

    // ==================== 应用图标操作 ====================

    /**
     * 20260328-陈伟华-查询应用图标列表
     */
    public List<AppIconVO> findAppIcons(AppIconVO vo) {
        AppIcon query = new AppIcon();
        return repository.findAppIcons(query).stream()
                .map(this::convertAppIconToVO)
                .toList();
    }

    /**
     * 20260328-陈伟华-保存应用图标
     */
    @Transactional
    public boolean saveAppIcon(AppIconVO vo, String userId) {
        AppIcon icon = new AppIcon();
        if (vo.getId() != null) {
            icon.setId(vo.getId());
        }
        icon.setName(vo.getName());
        icon.setIconUrl(vo.getIconUrl());
        icon.setBackgroundColor(vo.getBackgroundColor());
        icon.setJumpUrl(vo.getJumpUrl());
        icon.setOpenMode(vo.getOpenMode());
        icon.setSortOrder(vo.getSortOrder());
        icon.setStatus(vo.getStatus());
        icon.setUpdateBy(userId);
        icon.setUpdateTime(LocalDateTime.now());
        if (vo.getId() != null) {
            repository.updateAppIcon(icon);
        } else {
            icon.setCreateBy(userId);
            icon.setCreateTime(LocalDateTime.now());
            repository.saveAppIcon(icon);
        }
        return true;
    }

    /**
     * 20260328-陈伟华-删除应用图标
     */
    @Transactional
    public boolean deleteAppIcon(Long id) {
        return repository.deleteAppIcon(id);
    }

    // ==================== 转换方法 ====================

    private SystemConfigVO convertToVO(SystemConfig config) {
        if (config == null) return null;
        SystemConfigVO vo = new SystemConfigVO();
        vo.setId(config.getId());
        vo.setFontSize(config.getFontSize());
        vo.setMenuCss(config.getMenuCss());
        vo.setMenuWidth(config.getMenuWidth());
        vo.setCollapseIcon(config.getCollapseIcon());
        vo.setMenuAddress(config.getMenuAddress());
        vo.setMenuAddressMargin(config.getMenuAddressMargin());
        vo.setMenuAddressValue(config.getMenuAddressValue());
        vo.setMenuAddressSuffix(config.getMenuAddressSuffix());
        vo.setSystemWidth(config.getSystemWidth());
        vo.setSystemWidthValue(config.getSystemWidthValue());
        vo.setIndexBackground(config.getIndexBackground());
        vo.setIndexBackgroundValue(config.getIndexBackgroundValue());
        vo.setFlowCss(config.getFlowCss());
        vo.setWorkCss(config.getWorkCss());
        vo.setMarketServer(config.getMarketServer());
        vo.setSystemTitle(config.getSystemTitle());
        vo.setSystemTitleIcon(config.getSystemTitleIcon());
        vo.setLoginIcon(config.getLoginIcon());
        vo.setIsEnableWatermark(config.getIsEnableWatermark());
        vo.setWatermarkTransparent(config.getWatermarkTransparent());
        vo.setWatermarkShowContent(config.getWatermarkShowContent());
        vo.setIsBold(config.getIsBold());
        vo.setIsAutoConvert(config.getIsAutoConvert());
        vo.setAutoSaveSwitch(config.getAutoSaveSwitch());
        vo.setCooperateWithSwitch(config.getCooperateWithSwitch());
        vo.setImWebsocketEnabled(config.getImWebsocketEnabled());
        vo.setMaxConcurrentLogins(config.getMaxConcurrentLogins());

        // 流程详情界面配置字段（对齐 process-setting.vue）
        vo.setIndexWith(config.getIndexWith());
        vo.setHeadWith(config.getHeadWith());
        vo.setFlowWith(config.getFlowWith());
        vo.setFormWith(config.getFormWith());
        vo.setPublicFileWith(config.getPublicFileWith());
        vo.setRelatedDataWith(config.getRelatedDataWith());
        vo.setOpinionWith(config.getOpinionWith());
        vo.setPlugInWith(config.getPlugInWith());
        vo.setPlugInWithUrl(config.getPlugInWithUrl());
        vo.setPlugInWithPost(config.getPlugInWithPost());
        vo.setPlugInWithFileUrl(config.getPlugInWithFileUrl());
        vo.setPerview(config.getPerview());
        vo.setPerviewUrl(config.getPerviewUrl());
        vo.setPerviewPost(config.getPerviewPost());
        vo.setPerviewFileUrl(config.getPerviewFileUrl());
        vo.setAppid(config.getAppid());
        vo.setAppkey(config.getAppkey());
        vo.setDownloadHost(config.getDownloadHost());
        vo.setDomain(config.getDomain());
        vo.setModifier(config.getModifier());
        vo.setFileServerFlag(config.getFileServerFlag());
        vo.setFileServerIp(config.getFileServerIp());
        vo.setFileServerPort(config.getFileServerPort());
        vo.setFileServerRouteOne(config.getFileServerRouteOne());
        vo.setFileServerRouteTwo(config.getFileServerRouteTwo());
        vo.setFileServerRouteThree(config.getFileServerRouteThree());

        vo.setCreateBy(config.getCreateBy());
        vo.setCreateTime(config.getCreateTime() != null ? config.getCreateTime().format(DATE_FORMATTER) : null);
        vo.setUpdateBy(config.getUpdateBy());
        vo.setUpdateTime(config.getUpdateTime() != null ? config.getUpdateTime().format(DATE_FORMATTER) : null);
        return vo;
    }

    private IndexSettingVO convertIndexSettingToVO(IndexSetting setting) {
        IndexSettingVO vo = new IndexSettingVO();
        vo.setId(setting.getId());
        vo.setLayoutType(setting.getLayoutType());
        vo.setTypeValue(setting.getTypeValue());
        vo.setContent(setting.getContent());
        vo.setThematicType(setting.getThematicType());
        vo.setThematicColumn(setting.getThematicColumn());
        vo.setThematic(setting.getThematic());
        return vo;
    }

    private PersonalInfoVO convertPersonalInfoToVO(PersonalInformation info) {
        PersonalInfoVO vo = new PersonalInfoVO();
        vo.setId(info.getId());
        vo.setUserId(info.getUserId());
        vo.setHomeType(info.getHomeType());
        vo.setHomeTypeValue(info.getHomeTypeValue());
        vo.setDesktopToolStyle(info.getDesktopToolStyle());
        return vo;
    }

    // ==================== 自定义皮肤操作（样式相关菜单） ====================

    /**
     * 20260823-陈伟华-新增或保存一条自定义皮肤
     * 存在 id 则更新，否则新增；用户/部门列表以 JSON 文本落库
     */
    @Transactional
    public boolean saveCssSetting(CssSettingVO vo, String userId) {
        CssSetting setting = new CssSetting();
        if (vo.getId() != null) {
            setting.setId(vo.getId());
        }
        setting.setName(vo.getName());
        setting.setUseMemberList(toJson(vo.getUseMemberList()));
        setting.setDepartmentList(toJson(vo.getDepartmentList()));
        setting.setUpdateBy(userId);
        setting.setUpdateTime(LocalDateTime.now());
        if (vo.getId() == null) {
            setting.setCreateBy(userId);
            setting.setCreateTime(LocalDateTime.now());
        }
        repository.saveCssSetting(setting);
        return true;
    }

    /**
     * 20260823-陈伟华-查询自定义皮肤列表
     */
    public List<CssSettingVO> listCssSettings() {
        return repository.findCssSettings().stream().map(this::convertCssSettingToVO).toList();
    }

    /**
     * 20260823-陈伟华-删除自定义皮肤
     */
    @Transactional
    public boolean deleteCssSetting(Long id) {
        return repository.deleteCssSetting(id);
    }

    /**
     * 20260823-陈伟华-自定义皮肤实体 -> VO
     * JSON 文本字段解析失败时降级为空列表，保证前端可用
     */
    private CssSettingVO convertCssSettingToVO(CssSetting setting) {
        CssSettingVO vo = new CssSettingVO();
        vo.setId(setting.getId());
        vo.setName(setting.getName());
        vo.setUseMemberList(parseJsonList(setting.getUseMemberList()));
        vo.setDepartmentList(parseJsonList(setting.getDepartmentList()));
        return vo;
    }

    /**
     * 对象列表序列化为 JSON 文本；入参为空时返回 null
     */
    private String toJson(List<Map<String, Object>> list) {
        if (list == null || list.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(list);
        } catch (Exception e) {
            log.warn("序列化皮肤使用范围失败", e);
            return null;
        }
    }

    /**
     * JSON 文本反序列化为对象列表；文本为空或解析失败时返回空列表
     */
    private List<Map<String, Object>> parseJsonList(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() { });
        } catch (Exception e) {
            log.warn("解析皮肤使用范围失败: {}", json);
            return new ArrayList<>();
        }
    }

    private AppIconVO convertAppIconToVO(AppIcon icon) {
        AppIconVO vo = new AppIconVO();
        vo.setId(icon.getId());
        vo.setName(icon.getName());
        vo.setIconUrl(icon.getIconUrl());
        vo.setBackgroundColor(icon.getBackgroundColor());
        vo.setJumpUrl(icon.getJumpUrl());
        vo.setOpenMode(icon.getOpenMode());
        vo.setSortOrder(icon.getSortOrder());
        vo.setStatus(icon.getStatus());
        return vo;
    }
}

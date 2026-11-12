package org.flowengine.configuration.application.configuration.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.configuration.application.configuration.dto.*;
import org.flowengine.configuration.domain.model.configuration.entity.*;
import org.flowengine.configuration.domain.model.configuration.repository.PersonalConfigKVRepository;
import org.flowengine.configuration.domain.model.configuration.repository.SystemConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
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

    // 20261010-chenweihua：原为 infrastructure 的 PersonalConfigKVMapper，
    // 撞 R4 红线故改注入领域端口（实现 PersonalConfigKVRepositoryImpl 在 infrastructure）。
    // 端口方法与原 Mapper 一一对应，SQL 与 upsert 语义未变。
    private final PersonalConfigKVRepository personalConfigKVRepository;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ==================== B 组业务配置 KV 键定义（business-setting.vue 等消费） ====================

    private static final String KV_WAGA = "busi_waga";
    private static final String KV_CONTRACT = "busi_contract";
    private static final String KV_RECORD = "busi_record";
    private static final String KV_MEMBER_CHANNL = "busi_member_channl";
    private static final String KV_ADDRESS = "busi_address";
    private static final String KV_APP_INDEX = "busi_app_index";
    private static final String KV_LOGIN_URL = "busi_login_url";
    private static final String KV_APP_URL_SETTING = "busi_app_url_setting";
    private static final String KV_BUSINESS_SELECT = "busi_business_select";
    /** 20261112-chenweihua：帮文库（help-docs）首页配置 —— 顶部菜单/常用/热门文件夹、logo、文库名称 */
    private static final String KV_HELP_DOCS = "help_docs_config";

    // ==================== 系统配置操作 ====================

    /**
     * 20260328-陈伟华-查询系统配置
     */
    public SystemConfigVO findConfig() {
        List<SystemConfig> configs = repository.findAll(null);
        SystemConfigVO vo;
        if (configs.isEmpty()) {
            vo = new SystemConfigVO();
        } else {
            vo = convertToVO(configs.get(0));
            // 样式相关菜单需要自定义皮肤列表，一并返回
            vo.setCssSettinList(repository.findCssSettings().stream()
                    .map(this::convertCssSettingToVO)
                    .toList());
        }
        mergeBusiConfig(vo);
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
        // 20261002-整改：校验影响行数，种子行缺失时不再静默假成功
        if (repository.update(config) <= 0) {
            log.error("系统配置主数据更新失败（种子行缺失？）：id=1");
            return false;
        }

        // ==================== B 组字符串配置落 KV（updateInfo 携带时更新，business-setting.vue 等消费） ====================
        Map<String, Object> bizSelect = new HashMap<>();
        if (vo.getDefaultSelect() != null) bizSelect.put("defaultSelect", vo.getDefaultSelect());
        if (vo.getIndexThematicType() != null) bizSelect.put("indexThematicType", vo.getIndexThematicType());
        if (vo.getIndexColumn() != null) bizSelect.put("indexColumn", vo.getIndexColumn());
        if (vo.getIndexType() != null) bizSelect.put("indexType", vo.getIndexType());
        if (vo.getArticleThematicType() != null) bizSelect.put("articleThematicType", vo.getArticleThematicType());
        if (vo.getArticleColumn() != null) bizSelect.put("articleColumn", vo.getArticleColumn());
        if (vo.getArticleType() != null) bizSelect.put("articleType", vo.getArticleType());
        if (vo.getThematicType() != null) bizSelect.put("thematicType", vo.getThematicType());
        if (vo.getThematicColumn() != null) bizSelect.put("thematicColumn", vo.getThematicColumn());
        if (vo.getThematic() != null) bizSelect.put("thematic", vo.getThematic());
        if (!bizSelect.isEmpty()) {
            saveKvJson(KV_BUSINESS_SELECT, bizSelect, "人员选择器/信息系统/文章详情/专题详情配置", userId);
        }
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

    // ==================== B 组业务配置（20261002 整改：business-setting.vue / service-config-setting.vue 消费） ====================

    /**
     * 将 B 组 KV 配置 merge 进 SystemConfigVO，供 findData 返回
     * 前端 loadAllData 期望的 22 个字段全部来自 findData
     */
    private void mergeBusiConfig(SystemConfigVO vo) {
        // 20261002-整改：一次 IN 查询批量取回全部 B 组 KV，替代 6 次单键查询（findConfig 单请求 8 次 DB 压缩为 3 次）
        Map<String, String> kvMap = batchReadKv(
                KV_WAGA, KV_CONTRACT, KV_RECORD, KV_MEMBER_CHANNL, KV_ADDRESS, KV_BUSINESS_SELECT);

        // 工资/合同/人事档案
        Map<String, Object> waga = parseKvJson(kvMap.get(KV_WAGA));
        if (waga != null) {
            vo.setWagaMaintainList(asStringMapList(waga.get("wagaMaintainList")));
            vo.setWagaMonitorList(asStringMapList(waga.get("wagaMonitorList")));
        }
        Map<String, Object> contract = parseKvJson(kvMap.get(KV_CONTRACT));
        if (contract != null) {
            vo.setContractMaintainList(asStringMapList(contract.get("contractMaintainList")));
            vo.setContractMonitorList(asStringMapList(contract.get("contractMonitorList")));
        }
        Map<String, Object> record = parseKvJson(kvMap.get(KV_RECORD));
        if (record != null) {
            vo.setRecordMaintainList(asStringMapList(record.get("recordMaintainList")));
            vo.setRecordtMonitorList(asStringMapList(record.get("recordtMonitorList")));
        }

        // 成员渠道（前端 type: 3-全部公司用户 / 1-指定公司用户 / 4-全部公司角色 / 2-指定公司角色）
        List<Map<String, Object>> memberChannl = parseKvList(kvMap.get(KV_MEMBER_CHANNL));
        vo.setAllCompanyUserList(filterByType(memberChannl, "3"));
        vo.setAssignCompanyUserList(filterByType(memberChannl, "1"));
        vo.setAllCompanyRoleList(filterByType(memberChannl, "4"));
        vo.setAssignCompanyRoleList(filterByType(memberChannl, "2"));

        // 通讯录权限（前端 type: 1-查看 / 2-编辑）
        List<Map<String, Object>> addressList = parseKvList(kvMap.get(KV_ADDRESS));
        vo.setAddressBookLookList(filterByType(addressList, "1"));
        vo.setAddressBookEditList(filterByType(addressList, "2"));

        // 人员选择器/信息系统/文章详情/专题详情 下拉配置（updateInfo 保存的字符串字段）
        Map<String, Object> bizSelect = parseKvJson(kvMap.get(KV_BUSINESS_SELECT));
        if (bizSelect != null) {
            vo.setDefaultSelect(str(bizSelect.get("defaultSelect")));
            vo.setIndexThematicType(str(bizSelect.get("indexThematicType")));
            vo.setIndexColumn(str(bizSelect.get("indexColumn")));
            vo.setIndexType(str(bizSelect.get("indexType")));
            vo.setArticleThematicType(str(bizSelect.get("articleThematicType")));
            vo.setArticleColumn(str(bizSelect.get("articleColumn")));
            vo.setArticleType(str(bizSelect.get("articleType")));
            vo.setThematicType(str(bizSelect.get("thematicType")));
            vo.setThematicColumn(str(bizSelect.get("thematicColumn")));
            vo.setThematic(str(bizSelect.get("thematic")));
        }
    }

    /**
     * 20261002-整改：批量读 KV。一次 IN 查询 + 本地映射，替代 N 次单键查询
     */
    private Map<String, String> batchReadKv(String... keys) {
        if (keys.length == 0) {
            return new HashMap<>();
        }
        // 20261010-chenweihua：批量读下沉到端口实现，命中行拼 Map 的循环随之移走
        return personalConfigKVRepository.findValues(java.util.Arrays.asList(keys));
    }

    /**
     * saveWaga - 保存工资模块维护/监控人员
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveWaga(Map<String, Object> body, String userId) {
        return saveKvJson(KV_WAGA, body, "工资模块维护与监控人员配置", userId);
    }

    /**
     * saveContract - 保存合同模块维护/监控人员
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveContract(Map<String, Object> body, String userId) {
        return saveKvJson(KV_CONTRACT, body, "合同模块维护与监控人员配置", userId);
    }

    /**
     * saveRecord - 保存人事档案模块维护/监控人员
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveRecord(Map<String, Object> body, String userId) {
        return saveKvJson(KV_RECORD, body, "人事档案模块维护与监控人员配置", userId);
    }

    /**
     * 20261112-chenweihua：查询帮文库首页配置。
     * <p>未配置过时返回空 Map（不返回 null），前端按默认值兜底，避免调用方反复判空。</p>
     */
    public Map<String, Object> findHelpDocs() {
        Map<String, Object> config = readKvJson(KV_HELP_DOCS);
        return config == null ? new HashMap<>() : config;
    }

    /**
     * 20261112-chenweihua：保存帮文库首页配置（整份覆盖）。
     * <p>配置项之间互相独立，没有"按 id 增量合并"的语义，直接整体写入最简单也不会出现半截配置。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveHelpDocs(Map<String, Object> body, String userId) {
        return saveKvJson(KV_HELP_DOCS, body, "帮文库首页配置", userId);
    }

    /**
     * saveMemberChannl - 新增/更新成员渠道权限（按 id upsert）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveMemberChannl(Map<String, Object> body, String userId) {
        List<Map<String, Object>> list = readKvList(KV_MEMBER_CHANNL);
        Object id = body.get("id");
        boolean updated = false;
        for (int i = 0; i < list.size(); i++) {
            if (sameId(list.get(i).get("id"), id)) {
                list.set(i, body);
                updated = true;
                break;
            }
        }
        if (!updated) {
            if (id == null || String.valueOf(id).isBlank()) {
                body.put("id", IdWorker.getId());
            }
            list.add(body);
        }
        return saveKvList(KV_MEMBER_CHANNL, list, "成员渠道权限配置", userId);
    }

    /**
     * delMemberChannl - 按 id 删除成员渠道权限
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean delMemberChannl(Object id, String userId) {
        if (id == null) {
            return false;
        }
        List<Map<String, Object>> list = readKvList(KV_MEMBER_CHANNL);
        boolean removed = list.removeIf(item -> sameId(item.get("id"), id));
        if (!removed) {
            return true; // 目标不存在视为已删除
        }
        return saveKvList(KV_MEMBER_CHANNL, list, "成员渠道权限配置", userId);
    }

    /**
     * saveAddress - 新增/更新通讯录权限（按 id upsert，type: 1-查看 2-编辑）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveAddress(Map<String, Object> body, String userId) {
        List<Map<String, Object>> list = readKvList(KV_ADDRESS);
        Object id = body.get("id");
        boolean updated = false;
        for (int i = 0; i < list.size(); i++) {
            if (sameId(list.get(i).get("id"), id)) {
                list.set(i, body);
                updated = true;
                break;
            }
        }
        if (!updated) {
            if (id == null || String.valueOf(id).isBlank()) {
                body.put("id", IdWorker.getId());
            }
            list.add(body);
        }
        return saveKvList(KV_ADDRESS, list, "通讯录权限配置", userId);
    }

    /**
     * delAddress - 按 id 删除通讯录权限
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean delAddress(Object id, String userId) {
        if (id == null) {
            return false;
        }
        List<Map<String, Object>> list = readKvList(KV_ADDRESS);
        boolean removed = list.removeIf(item -> sameId(item.get("id"), id));
        if (!removed) {
            return true;
        }
        return saveKvList(KV_ADDRESS, list, "通讯录权限配置", userId);
    }

    /**
     * saveAppIndex - 保存 APP 首页选项卡（数组 upsert）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveAppIndex(Map<String, Object> body, String userId) {
        return upsertListItem(KV_APP_INDEX, body, "APP首页选项卡配置", userId);
    }

    /**
     * dleAppIndex - 删除 APP 首页选项卡
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean dleAppIndex(Object id, String userId) {
        return removeListItem(KV_APP_INDEX, id, "APP首页选项卡配置", userId);
    }

    /**
     * saveLoginUrl - 保存登录链接配置（数组 upsert）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveLoginUrl(Map<String, Object> body, String userId) {
        return upsertListItem(KV_LOGIN_URL, body, "登录链接配置", userId);
    }

    /**
     * delLoginUrl - 删除登录链接配置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean delLoginUrl(Object id, String userId) {
        return removeListItem(KV_LOGIN_URL, id, "登录链接配置", userId);
    }

    /**
     * saveAppUrlSettin - 保存 APP 引导页/URL 设置（数组 upsert）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveAppUrlSettin(Map<String, Object> body, String userId) {
        return upsertListItem(KV_APP_URL_SETTING, body, "APP引导页URL设置", userId);
    }

    /**
     * dleAppUrlSettin - 删除 APP 引导页/URL 设置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean dleAppUrlSettin(Object id, String userId) {
        return removeListItem(KV_APP_URL_SETTING, id, "APP引导页URL设置", userId);
    }

    // ==================== B 组 KV 通用读写 ====================

    /** 按规则对列表按 type 字段过滤 */
    private List<Map<String, Object>> filterByType(List<Map<String, Object>> list, String type) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (list == null) {
            return result;
        }
        for (Map<String, Object> item : list) {
            Object t = item.get("type");
            if (t != null && String.valueOf(t).equals(type)) {
                result.add(item);
            }
        }
        return result;
    }

    private List<Map<String, Object>> asStringMapList(Object value) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (value instanceof List<?> raw) {
            for (Object item : raw) {
                if (item instanceof Map<?, ?> m) {
                    Map<String, Object> copy = new HashMap<>();
                    m.forEach((k, v) -> copy.put(String.valueOf(k), v));
                    result.add(copy);
                }
            }
        }
        return result;
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private boolean upsertListItem(String key, Map<String, Object> body, String desc, String userId) {
        List<Map<String, Object>> list = readKvList(key);
        Object id = body.get("id");
        boolean updated = false;
        for (int i = 0; i < list.size(); i++) {
            if (sameId(list.get(i).get("id"), id)) {
                list.set(i, body);
                updated = true;
                break;
            }
        }
        if (!updated) {
            if (id == null || String.valueOf(id).isBlank()) {
                body.put("id", IdWorker.getId());
            }
            list.add(body);
        }
        return saveKvList(key, list, desc, userId);
    }

    private boolean removeListItem(String key, Object id, String desc, String userId) {
        if (id == null) {
            return false;
        }
        List<Map<String, Object>> list = readKvList(key);
        boolean removed = list.removeIf(item -> sameId(item.get("id"), id));
        if (!removed) {
            return true;
        }
        return saveKvList(key, list, desc, userId);
    }

    private Map<String, Object> readKvJson(String key) {
        return parseKvJson(personalConfigKVRepository.findValue(key));
    }

    private List<Map<String, Object>> readKvList(String key) {
        return parseKvList(personalConfigKVRepository.findValue(key));
    }

    /** 解析 KV JSON 为 Map，空值/解析失败返回 null（不查库） */
    private Map<String, Object> parseKvJson(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() { });
        } catch (Exception e) {
            log.warn("解析配置失败 json={}", json, e);
            return null;
        }
    }

    /** 解析 KV JSON 为 List，空值/解析失败返回空列表（不查库） */
    private List<Map<String, Object>> parseKvList(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() { });
        } catch (Exception e) {
            log.warn("解析配置列表失败 json={}", json, e);
            return new ArrayList<>();
        }
    }

    private boolean saveKvJson(String key, Map<String, Object> body, String desc, String userId) {
        try {
            String json = objectMapper.writeValueAsString(body == null ? Map.of() : body);
            return writeKv(key, json, desc, userId);
        } catch (Exception e) {
            log.error("序列化配置失败 configKey={}", key, e);
            return false;
        }
    }

    private boolean saveKvList(String key, List<Map<String, Object>> list, String desc, String userId) {
        try {
            String json = objectMapper.writeValueAsString(list == null ? new ArrayList<>() : list);
            return writeKv(key, json, desc, userId);
        } catch (Exception e) {
            log.error("序列化配置列表失败 configKey={}", key, e);
            return false;
        }
    }

    /** id 比较（兼容前端字符串/数字两种类型） */
    private boolean sameId(Object a, Object b) {
        if (a == null || b == null) {
            return false;
        }
        return String.valueOf(a).equals(String.valueOf(b));
    }

    /** 存在则更新、不存在则插入；单条原子 upsert（PG 部分唯一索引兜底并发双插），返回真实写库结果，杜绝假成功 */
    private boolean writeKv(String key, String json, String desc, String userId) {
        int rows = personalConfigKVRepository.upsert(IdWorker.getId(), key, json, desc, userId);
        if (rows <= 0) {
            log.error("业务配置落库失败(假成功风险)：configKey={}", key);
        }
        return rows > 0;
    }
}

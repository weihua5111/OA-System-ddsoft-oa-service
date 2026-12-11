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
import org.flowengine.configuration.domain.model.configuration.value.BusinessSelectSettings;
import org.flowengine.configuration.domain.model.configuration.value.ConfigKvEntries;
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
 * 系统配置应用服务
 * 封装系统配置相关的业务用例
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemConfigApplicationService {

    private final SystemConfigRepository repository;

    private final ObjectMapper objectMapper;

    // 原为 infrastructure 的 PersonalConfigKVMapper，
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
    /** 帮文库（help-docs）首页配置 —— 顶部菜单/常用/热门文件夹、logo、文库名称 */
    private static final String KV_HELP_DOCS = "help_docs_config";

    // ==================== 系统配置操作 ====================

    /**
     * 查询系统配置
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
     * 更新系统配置
     * process-setting.vue）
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
        // 校验影响行数，种子行缺失时不再静默假成功
        if (repository.update(config) <= 0) {
            log.error("系统配置主数据更新失败（种子行缺失？）：id=1");
            return false;
        }

        // ==================== B 组字符串配置落 KV（updateInfo 携带时更新，business-setting.vue 等消费） ====================
        Map<String, Object> bizSelect = BusinessSelectSettings.of(
                vo.getDefaultSelect(), vo.getIndexThematicType(), vo.getIndexColumn(), vo.getIndexType(),
                vo.getArticleThematicType(), vo.getArticleColumn(), vo.getArticleType(),
                vo.getThematicType(), vo.getThematicColumn(), vo.getThematic()).toKvMap();
        if (!bizSelect.isEmpty()) {
            saveKvJson(KV_BUSINESS_SELECT, bizSelect, "人员选择器/信息系统/文章详情/专题详情配置", userId);
        }
        return true;
    }

    // ==================== 首页设置操作 ====================

    /**
     * 查询首页设置
     */
    public List<IndexSettingVO> findIndexSettings() {
        return repository.findIndexSettings().stream()
                .map(this::convertIndexSettingToVO)
                .toList();
    }

    /**
     * 保存首页设置
     */
    @Transactional
    public boolean saveIndexSetting(IndexSettingVO vo, String userId) {
        IndexSetting setting = new IndexSetting();
        if (vo.getId() != null) {
            setting.setId(vo.getId());
        }
        setting.applyEdit(vo.getLayoutType(), vo.getTypeValue(), vo.getContent(),
                vo.getThematicType(), vo.getThematicColumn(), vo.getThematic(), userId);
        if (vo.getId() != null) {
            repository.updateIndexSetting(setting);
        } else {
            setting.stampCreateAudit(userId);
            repository.saveIndexSetting(setting);
        }
        return true;
    }

    /**
     * 删除首页设置
     */
    @Transactional
    public boolean deleteIndexSetting(Long id) {
        return repository.deleteIndexSetting(id);
    }

    // ==================== 个人信息操作 ====================

    /**
     * 获取个人信息
     */
    public PersonalInfoVO getPersonalInfo(String userId) {
        Optional<PersonalInformation> infoOpt = repository.findPersonalInfoByUserId(userId);
        return infoOpt.map(this::convertPersonalInfoToVO).orElse(null);
    }

    /**
     * 保存个人信息
     */
    @Transactional
    public boolean savePersonalInfo(PersonalInfoVO vo, String userId) {
        Optional<PersonalInformation> existingOpt = repository.findPersonalInfoByUserId(userId);
        PersonalInformation info;
        if (existingOpt.isPresent()) {
            info = existingOpt.get();
            info.applyHomeSetting(vo.getHomeType(), vo.getHomeTypeValue(), vo.getDesktopToolStyle(), userId);
            repository.updatePersonalInfo(info);
        } else {
            info = PersonalInformation.initForCreate(userId, vo.getHomeType(), vo.getHomeTypeValue(),
                    vo.getDesktopToolStyle());
            repository.savePersonalInfo(info);
        }
        return true;
    }

    // ==================== 应用图标操作 ====================

    /**
     * 查询应用图标列表
     */
    public List<AppIconVO> findAppIcons(AppIconVO vo) {
        AppIcon query = new AppIcon();
        return repository.findAppIcons(query).stream()
                .map(this::convertAppIconToVO)
                .toList();
    }

    /**
     * 保存应用图标
     */
    @Transactional
    public boolean saveAppIcon(AppIconVO vo, String userId) {
        AppIcon icon = new AppIcon();
        if (vo.getId() != null) {
            icon.setId(vo.getId());
        }
        icon.applyEdit(vo.getName(), vo.getIconUrl(), vo.getBackgroundColor(), vo.getJumpUrl(),
                vo.getOpenMode(), vo.getSortOrder(), vo.getStatus(), userId);
        if (vo.getId() != null) {
            repository.updateAppIcon(icon);
        } else {
            icon.stampCreateAudit(userId);
            repository.saveAppIcon(icon);
        }
        return true;
    }

    /**
     * 删除应用图标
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
     * 新增或保存一条自定义皮肤
     * 存在 id 则更新，否则新增；用户/部门列表以 JSON 文本落库
     */
    @Transactional
    public boolean saveCssSetting(CssSettingVO vo, String userId) {
        CssSetting setting = new CssSetting();
        if (vo.getId() != null) {
            setting.setId(vo.getId());
        }
        setting.applyEdit(vo.getName(), toJson(vo.getUseMemberList()), toJson(vo.getDepartmentList()), userId);
        if (vo.getId() == null) {
            setting.stampCreateAudit(userId);
        }
        repository.saveCssSetting(setting);
        return true;
    }

    /**
     * 查询自定义皮肤列表
     */
    public List<CssSettingVO> listCssSettings() {
        return repository.findCssSettings().stream().map(this::convertCssSettingToVO).toList();
    }

    /**
     * 删除自定义皮肤
     */
    @Transactional
    public boolean deleteCssSetting(Long id) {
        return repository.deleteCssSetting(id);
    }

    /**
     * 自定义皮肤实体 -> VO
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
        // 一次 IN 查询批量取回全部 B 组 KV，替代 6 次单键查询（findConfig 单请求 8 次 DB 压缩为 3 次）
        Map<String, String> kvMap = batchReadKv(
                KV_WAGA, KV_CONTRACT, KV_RECORD, KV_MEMBER_CHANNL, KV_ADDRESS, KV_BUSINESS_SELECT);

        // 工资/合同/人事档案
        Map<String, Object> waga = parseKvJson(kvMap.get(KV_WAGA));
        if (waga != null) {
            vo.setWagaMaintainList(ConfigKvEntries.resolveStringMapList(waga.get("wagaMaintainList")));
            vo.setWagaMonitorList(ConfigKvEntries.resolveStringMapList(waga.get("wagaMonitorList")));
        }
        Map<String, Object> contract = parseKvJson(kvMap.get(KV_CONTRACT));
        if (contract != null) {
            vo.setContractMaintainList(ConfigKvEntries.resolveStringMapList(contract.get("contractMaintainList")));
            vo.setContractMonitorList(ConfigKvEntries.resolveStringMapList(contract.get("contractMonitorList")));
        }
        Map<String, Object> record = parseKvJson(kvMap.get(KV_RECORD));
        if (record != null) {
            vo.setRecordMaintainList(ConfigKvEntries.resolveStringMapList(record.get("recordMaintainList")));
            vo.setRecordtMonitorList(ConfigKvEntries.resolveStringMapList(record.get("recordtMonitorList")));
        }

        // 成员渠道（前端 type: 3-全部公司用户 / 1-指定公司用户 / 4-全部公司角色 / 2-指定公司角色）
        ConfigKvEntries memberChannl = ConfigKvEntries.of(parseKvList(kvMap.get(KV_MEMBER_CHANNL)));
        vo.setAllCompanyUserList(memberChannl.filterByType("3"));
        vo.setAssignCompanyUserList(memberChannl.filterByType("1"));
        vo.setAllCompanyRoleList(memberChannl.filterByType("4"));
        vo.setAssignCompanyRoleList(memberChannl.filterByType("2"));

        // 通讯录权限（前端 type: 1-查看 / 2-编辑）
        ConfigKvEntries addressList = ConfigKvEntries.of(parseKvList(kvMap.get(KV_ADDRESS)));
        vo.setAddressBookLookList(addressList.filterByType("1"));
        vo.setAddressBookEditList(addressList.filterByType("2"));

        // 人员选择器/信息系统/文章详情/专题详情 下拉配置（updateInfo 保存的字符串字段）
        Map<String, Object> bizSelect = parseKvJson(kvMap.get(KV_BUSINESS_SELECT));
        if (bizSelect != null) {
            BusinessSelectSettings settings = BusinessSelectSettings.fromKvMap(bizSelect);
            vo.setDefaultSelect(settings.getDefaultSelect());
            vo.setIndexThematicType(settings.getIndexThematicType());
            vo.setIndexColumn(settings.getIndexColumn());
            vo.setIndexType(settings.getIndexType());
            vo.setArticleThematicType(settings.getArticleThematicType());
            vo.setArticleColumn(settings.getArticleColumn());
            vo.setArticleType(settings.getArticleType());
            vo.setThematicType(settings.getThematicType());
            vo.setThematicColumn(settings.getThematicColumn());
            vo.setThematic(settings.getThematic());
        }
    }

    /**
     * 批量读 KV。一次 IN 查询 + 本地映射，替代 N 次单键查询
     */
    private Map<String, String> batchReadKv(String... keys) {
        if (keys.length == 0) {
            return new HashMap<>();
        }
        // 批量读下沉到端口实现，命中行拼 Map 的循环随之移走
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
     * 查询帮文库首页配置。
     * <p>未配置过时返回空 Map（不返回 null），前端按默认值兜底，避免调用方反复判空。</p>
     */
    public Map<String, Object> findHelpDocs() {
        Map<String, Object> config = readKvJson(KV_HELP_DOCS);
        return config == null ? new HashMap<>() : config;
    }

    /**
     * 保存帮文库首页配置（整份覆盖）。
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
        ConfigKvEntries entries = ConfigKvEntries.of(readKvList(KV_MEMBER_CHANNL));
        entries.applyUpsert(body, IdWorker::getId);
        return saveKvList(KV_MEMBER_CHANNL, entries.toList(), "成员渠道权限配置", userId);
    }

    /**
     * delMemberChannl - 按 id 删除成员渠道权限
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean delMemberChannl(Object id, String userId) {
        if (id == null) {
            return false;
        }
        ConfigKvEntries entries = ConfigKvEntries.of(readKvList(KV_MEMBER_CHANNL));
        if (!entries.removeById(id)) {
            return true; // 目标不存在视为已删除
        }
        return saveKvList(KV_MEMBER_CHANNL, entries.toList(), "成员渠道权限配置", userId);
    }

    /**
     * saveAddress - 新增/更新通讯录权限（按 id upsert，type: 1-查看 2-编辑）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveAddress(Map<String, Object> body, String userId) {
        ConfigKvEntries entries = ConfigKvEntries.of(readKvList(KV_ADDRESS));
        entries.applyUpsert(body, IdWorker::getId);
        return saveKvList(KV_ADDRESS, entries.toList(), "通讯录权限配置", userId);
    }

    /**
     * delAddress - 按 id 删除通讯录权限
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean delAddress(Object id, String userId) {
        if (id == null) {
            return false;
        }
        ConfigKvEntries entries = ConfigKvEntries.of(readKvList(KV_ADDRESS));
        if (!entries.removeById(id)) {
            return true;
        }
        return saveKvList(KV_ADDRESS, entries.toList(), "通讯录权限配置", userId);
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

    private boolean upsertListItem(String key, Map<String, Object> body, String desc, String userId) {
        ConfigKvEntries entries = ConfigKvEntries.of(readKvList(key));
        entries.applyUpsert(body, IdWorker::getId);
        return saveKvList(key, entries.toList(), desc, userId);
    }

    private boolean removeListItem(String key, Object id, String desc, String userId) {
        if (id == null) {
            return false;
        }
        ConfigKvEntries entries = ConfigKvEntries.of(readKvList(key));
        if (!entries.removeById(id)) {
            return true;
        }
        return saveKvList(key, entries.toList(), desc, userId);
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

    /** 存在则更新、不存在则插入；单条原子 upsert（PG 部分唯一索引兜底并发双插），返回真实写库结果，杜绝假成功 */
    private boolean writeKv(String key, String json, String desc, String userId) {
        int rows = personalConfigKVRepository.upsert(IdWorker.getId(), key, json, desc, userId);
        if (rows <= 0) {
            log.error("业务配置落库失败(假成功风险)：configKey={}", key);
        }
        return rows > 0;
    }
}

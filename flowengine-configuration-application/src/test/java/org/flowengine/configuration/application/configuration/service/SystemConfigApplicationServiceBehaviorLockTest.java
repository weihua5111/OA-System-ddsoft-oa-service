package org.flowengine.configuration.application.configuration.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.configuration.application.configuration.dto.AppIconVO;
import org.flowengine.configuration.application.configuration.dto.CssSettingVO;
import org.flowengine.configuration.application.configuration.dto.IndexSettingVO;
import org.flowengine.configuration.application.configuration.dto.PersonalInfoVO;
import org.flowengine.configuration.application.configuration.dto.SystemConfigVO;
import org.flowengine.configuration.domain.model.configuration.entity.AppIcon;
import org.flowengine.configuration.domain.model.configuration.entity.CssSetting;
import org.flowengine.configuration.domain.model.configuration.entity.IndexSetting;
import org.flowengine.configuration.domain.model.configuration.entity.PersonalInformation;
import org.flowengine.configuration.domain.model.configuration.entity.SystemConfig;
import org.flowengine.configuration.domain.model.configuration.repository.PersonalConfigKVRepository;
import org.flowengine.configuration.domain.model.configuration.repository.SystemConfigRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 系统配置应用服务纯规则的行为锁定测试（重构前先写先绿，configuration 域首批测试）。
 *
 * <p>锁定对象是 SystemConfigApplicationService 里不依赖登录态的规则在公共入口上的
 * <b>当前</b>表现：KV 列表 upsert/删除语义（字符串/数字 id 兼容、空白 id 生成雪花 id、
 * 删除不存在视为已删除）、type 四桶/两桶过滤、JSON 容错降级（null/空串/非法值）、
 * 业务下拉「携带才更新」的非 null 收集、各保存入口的创建/更新审计缺省。
 * 规则搬进领域实体/值对象后本文件一行不改，仍须全绿。
 *
 * <p>仓储用 Mockito 桩；ObjectMapper 用真实实例（与容器注入的默认配置一致，
 * 解析容错行为按现状锁定，不修任何看似 bug 的降级）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class SystemConfigApplicationServiceBehaviorLockTest {

    private static final String KV_WAGA = "busi_waga";
    private static final String KV_CONTRACT = "busi_contract";
    private static final String KV_RECORD = "busi_record";
    private static final String KV_MEMBER_CHANNL = "busi_member_channl";
    private static final String KV_ADDRESS = "busi_address";
    private static final String KV_APP_INDEX = "busi_app_index";
    private static final String KV_LOGIN_URL = "busi_login_url";
    private static final String KV_APP_URL_SETTING = "busi_app_url_setting";
    private static final String KV_BUSINESS_SELECT = "busi_business_select";
    private static final String KV_HELP_DOCS = "help_docs_config";

    private static final String USER = "u1";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private SystemConfigRepository repository;

    @Mock
    private PersonalConfigKVRepository kvRepository;

    private SystemConfigApplicationService service() {
        return new SystemConfigApplicationService(repository, objectMapper, kvRepository);
    }

    private Map<String, String> kvMap(String... keyValues) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put(keyValues[i], keyValues[i + 1]);
        }
        return map;
    }

    private List<Map<String, Object>> readJsonList(String json) throws Exception {
        return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() { });
    }

    private Map<String, Object> readJsonMap(String json) throws Exception {
        return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() { });
    }

    // ==================== findConfig / mergeBusiConfig ====================

    @Test
    void 查询_无系统配置行时返回空VO且成员通讯录列表为空列表而非null() {
        when(repository.findAll(null)).thenReturn(List.of());
        when(kvRepository.findValues(anyList())).thenReturn(new HashMap<>());

        SystemConfigVO vo = service().findConfig();

        assertNull(vo.getId());
        assertNull(vo.getSystemTitle());
        assertNotNull(vo.getAllCompanyUserList());
        assertTrue(vo.getAllCompanyUserList().isEmpty());
        assertTrue(vo.getAssignCompanyUserList().isEmpty());
        assertTrue(vo.getAllCompanyRoleList().isEmpty());
        assertTrue(vo.getAssignCompanyRoleList().isEmpty());
        assertTrue(vo.getAddressBookLookList().isEmpty());
        assertTrue(vo.getAddressBookEditList().isEmpty());
        assertNull(vo.getWagaMaintainList());
        assertNull(vo.getContractMaintainList());
        assertNull(vo.getRecordMaintainList());
        assertNull(vo.getDefaultSelect());
        verify(repository, never()).findCssSettings();
    }

    @Test
    void 查询_有配置行时取第一行并附带皮肤列表与格式化时间() {
        SystemConfig first = new SystemConfig();
        first.setId(1L);
        first.setSystemTitle("OA系统");
        first.setCreateTime(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        SystemConfig second = new SystemConfig();
        second.setId(2L);
        second.setSystemTitle("第二行");
        when(repository.findAll(null)).thenReturn(List.of(first, second));
        CssSetting css = new CssSetting();
        css.setId(7L);
        css.setName("皮肤A");
        css.setUseMemberList("not-json");
        when(repository.findCssSettings()).thenReturn(List.of(css));
        when(kvRepository.findValues(anyList())).thenReturn(new HashMap<>());

        SystemConfigVO vo = service().findConfig();

        assertEquals(1L, vo.getId());
        assertEquals("OA系统", vo.getSystemTitle());
        assertEquals("2026-01-02 03:04:05", vo.getCreateTime());
        assertNull(vo.getUpdateTime());
        assertEquals(1, vo.getCssSettinList().size());
        assertEquals("皮肤A", vo.getCssSettinList().get(0).getName());
        assertTrue(vo.getCssSettinList().get(0).getUseMemberList().isEmpty());
    }

    @Test
    void 查询_工资合同档案KV解析为字符串键列表且非Map元素被跳过() throws Exception {
        when(repository.findAll(null)).thenReturn(List.of());
        String waga = "{\"wagaMaintainList\":[{\"userId\":1,\"userName\":\"张三\"},\"str\",{\"2\":\"x\"}],"
                + "\"wagaMonitorList\":\"notList\"}";
        String contract = "{\"contractMaintainList\":[{\"userId\":2}],\"contractMonitorList\":[]}";
        String record = "{\"recordMaintainList\":[{\"userId\":3}],\"recordtMonitorList\":[{\"userId\":4}]}";
        when(kvRepository.findValues(anyList())).thenReturn(kvMap(
                KV_WAGA, waga, KV_CONTRACT, contract, KV_RECORD, record));

        SystemConfigVO vo = service().findConfig();

        assertEquals(2, vo.getWagaMaintainList().size());
        assertEquals("张三", vo.getWagaMaintainList().get(0).get("userName"));
        assertEquals("x", vo.getWagaMaintainList().get(1).get("2"));
        assertNotNull(vo.getWagaMonitorList());
        assertTrue(vo.getWagaMonitorList().isEmpty());
        assertEquals(1, vo.getContractMaintainList().size());
        assertTrue(vo.getContractMonitorList().isEmpty());
        assertEquals(1, vo.getRecordMaintainList().size());
        assertEquals(1, vo.getRecordtMonitorList().size());
    }

    @Test
    void 查询_非法JSON的工资配置降级为null字段() {
        when(repository.findAll(null)).thenReturn(List.of());
        when(kvRepository.findValues(anyList())).thenReturn(kvMap(KV_WAGA, "not-json"));

        SystemConfigVO vo = service().findConfig();

        assertNull(vo.getWagaMaintainList());
        assertNull(vo.getWagaMonitorList());
    }

    @Test
    void 查询_成员渠道按type四桶过滤_数字type按字符串匹配_null与缺键排除() {
        when(repository.findAll(null)).thenReturn(List.of());
        String channels = "[{\"id\":\"1\",\"type\":\"3\"},{\"id\":\"2\",\"type\":1},"
                + "{\"id\":\"3\",\"type\":\"4\"},{\"id\":\"4\",\"type\":\"2\"},"
                + "{\"id\":\"5\",\"type\":null},{\"id\":\"6\"}]";
        when(kvRepository.findValues(anyList())).thenReturn(kvMap(KV_MEMBER_CHANNL, channels));

        SystemConfigVO vo = service().findConfig();

        assertEquals(1, vo.getAllCompanyUserList().size());
        assertEquals("1", vo.getAllCompanyUserList().get(0).get("id"));
        assertEquals(1, vo.getAssignCompanyUserList().size());
        assertEquals("2", vo.getAssignCompanyUserList().get(0).get("id"));
        assertEquals(1, vo.getAllCompanyRoleList().size());
        assertEquals("3", vo.getAllCompanyRoleList().get(0).get("id"));
        assertEquals(1, vo.getAssignCompanyRoleList().size());
        assertEquals("4", vo.getAssignCompanyRoleList().get(0).get("id"));
    }

    @Test
    void 查询_通讯录权限按type一二过滤() {
        when(repository.findAll(null)).thenReturn(List.of());
        String address = "[{\"id\":\"1\",\"type\":\"1\"},{\"id\":\"2\",\"type\":\"2\"},{\"id\":\"3\",\"type\":\"3\"}]";
        when(kvRepository.findValues(anyList())).thenReturn(kvMap(KV_ADDRESS, address));

        SystemConfigVO vo = service().findConfig();

        assertEquals(1, vo.getAddressBookLookList().size());
        assertEquals("1", vo.getAddressBookLookList().get(0).get("id"));
        assertEquals(1, vo.getAddressBookEditList().size());
        assertEquals("2", vo.getAddressBookEditList().get(0).get("id"));
    }

    @Test
    void 查询_业务下拉配置数字与布尔值转字符串_缺键为null() {
        when(repository.findAll(null)).thenReturn(List.of());
        when(kvRepository.findValues(anyList())).thenReturn(kvMap(
                KV_BUSINESS_SELECT, "{\"defaultSelect\":123,\"indexType\":true}"));

        SystemConfigVO vo = service().findConfig();

        assertEquals("123", vo.getDefaultSelect());
        assertEquals("true", vo.getIndexType());
        assertNull(vo.getIndexColumn());
        assertNull(vo.getThematic());
    }

    @Test
    void 查询_业务下拉非法JSON时十字段全null() {
        when(repository.findAll(null)).thenReturn(List.of());
        when(kvRepository.findValues(anyList())).thenReturn(kvMap(KV_BUSINESS_SELECT, "{bad"));

        SystemConfigVO vo = service().findConfig();

        assertNull(vo.getDefaultSelect());
        assertNull(vo.getIndexThematicType());
        assertNull(vo.getIndexColumn());
        assertNull(vo.getIndexType());
        assertNull(vo.getArticleThematicType());
        assertNull(vo.getArticleColumn());
        assertNull(vo.getArticleType());
        assertNull(vo.getThematicType());
        assertNull(vo.getThematicColumn());
        assertNull(vo.getThematic());
    }

    // ==================== updateConfig ====================

    @Test
    void 更新_影响行数为0时返回false且不落KV() {
        when(repository.update(any(SystemConfig.class))).thenReturn(0);
        SystemConfigVO vo = new SystemConfigVO();
        vo.setDefaultSelect("x");

        assertFalse(service().updateConfig(vo, USER));

        verify(kvRepository, never()).upsert(anyLong(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void 更新_固定ID为1且记录操作人与字段拷贝() {
        when(repository.update(any(SystemConfig.class))).thenReturn(1);
        SystemConfigVO vo = new SystemConfigVO();
        vo.setSystemTitle("标题");
        vo.setFontSize("14");
        vo.setMaxConcurrentLogins(5);

        assertTrue(service().updateConfig(vo, USER));

        ArgumentCaptor<SystemConfig> captor = ArgumentCaptor.forClass(SystemConfig.class);
        verify(repository).update(captor.capture());
        SystemConfig saved = captor.getValue();
        assertEquals(1L, saved.getId());
        assertEquals(USER, saved.getUpdateBy());
        assertNotNull(saved.getUpdateTime());
        assertEquals("标题", saved.getSystemTitle());
        assertEquals("14", saved.getFontSize());
        assertEquals(5, saved.getMaxConcurrentLogins());
    }

    @Test
    void 更新_业务下拉仅携带非null字段才落KV() throws Exception {
        when(repository.update(any(SystemConfig.class))).thenReturn(1);
        when(kvRepository.upsert(anyLong(), anyString(), anyString(), anyString(), anyString())).thenReturn(1);
        SystemConfigVO vo = new SystemConfigVO();
        vo.setDefaultSelect("a");
        vo.setIndexType("b");

        assertTrue(service().updateConfig(vo, USER));

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(kvRepository).upsert(anyLong(), eq(KV_BUSINESS_SELECT), json.capture(),
                eq("人员选择器/信息系统/文章详情/专题详情配置"), eq(USER));
        Map<String, Object> map = readJsonMap(json.getValue());
        assertEquals(2, map.size());
        assertEquals("a", map.get("defaultSelect"));
        assertEquals("b", map.get("indexType"));
    }

    @Test
    void 更新_业务下拉十字段全null时不写KV() {
        when(repository.update(any(SystemConfig.class))).thenReturn(1);

        assertTrue(service().updateConfig(new SystemConfigVO(), USER));

        verify(kvRepository, never()).upsert(anyLong(), anyString(), anyString(), anyString(), anyString());
    }

    // ==================== 首页设置 / 个人信息 / 应用图标 / 皮肤 ====================

    @Test
    void 首页设置_无ID走新增并落创建与更新审计() {
        IndexSettingVO vo = new IndexSettingVO();
        vo.setLayoutType("grid");
        vo.setTypeValue("v");
        vo.setContent("c");
        vo.setThematicType("t");
        vo.setThematicColumn("col");
        vo.setThematic("th");

        assertTrue(service().saveIndexSetting(vo, USER));

        ArgumentCaptor<IndexSetting> captor = ArgumentCaptor.forClass(IndexSetting.class);
        verify(repository).saveIndexSetting(captor.capture());
        verify(repository, never()).updateIndexSetting(any());
        IndexSetting saved = captor.getValue();
        assertNull(saved.getId());
        assertEquals("grid", saved.getLayoutType());
        assertEquals("v", saved.getTypeValue());
        assertEquals("c", saved.getContent());
        assertEquals("t", saved.getThematicType());
        assertEquals("col", saved.getThematicColumn());
        assertEquals("th", saved.getThematic());
        assertEquals(USER, saved.getCreateBy());
        assertNotNull(saved.getCreateTime());
        assertEquals(USER, saved.getUpdateBy());
        assertNotNull(saved.getUpdateTime());
    }

    @Test
    void 首页设置_有ID走更新且不落创建审计() {
        IndexSettingVO vo = new IndexSettingVO();
        vo.setId(5L);
        vo.setLayoutType("list");

        assertTrue(service().saveIndexSetting(vo, USER));

        ArgumentCaptor<IndexSetting> captor = ArgumentCaptor.forClass(IndexSetting.class);
        verify(repository).updateIndexSetting(captor.capture());
        verify(repository, never()).saveIndexSetting(any());
        IndexSetting saved = captor.getValue();
        assertEquals(5L, saved.getId());
        assertEquals("list", saved.getLayoutType());
        assertNull(saved.getCreateBy());
        assertNull(saved.getCreateTime());
        assertEquals(USER, saved.getUpdateBy());
        assertNotNull(saved.getUpdateTime());
    }

    @Test
    void 个人信息_已存在时更新三字段且不覆盖归属与创建审计() {
        PersonalInformation existing = new PersonalInformation();
        existing.setId(9L);
        existing.setUserId(USER);
        existing.setHomeType("old");
        existing.setCreateBy("creator");
        LocalDateTime createTime = LocalDateTime.of(2020, 1, 1, 0, 0);
        existing.setCreateTime(createTime);
        when(repository.findPersonalInfoByUserId(USER)).thenReturn(Optional.of(existing));
        PersonalInfoVO vo = new PersonalInfoVO();
        vo.setHomeType("new");
        vo.setHomeTypeValue("nv");
        vo.setDesktopToolStyle("ds");

        assertTrue(service().savePersonalInfo(vo, USER));

        verify(repository).updatePersonalInfo(existing);
        verify(repository, never()).savePersonalInfo(any());
        assertEquals("new", existing.getHomeType());
        assertEquals("nv", existing.getHomeTypeValue());
        assertEquals("ds", existing.getDesktopToolStyle());
        assertEquals(USER, existing.getUpdateBy());
        assertNotNull(existing.getUpdateTime());
        assertEquals(USER, existing.getUserId());
        assertEquals("creator", existing.getCreateBy());
        assertEquals(createTime, existing.getCreateTime());
    }

    @Test
    void 个人信息_不存在时新建并落创建审计_更新审计保持null() {
        when(repository.findPersonalInfoByUserId(USER)).thenReturn(Optional.empty());
        PersonalInfoVO vo = new PersonalInfoVO();
        vo.setHomeType("h");
        vo.setHomeTypeValue("hv");
        vo.setDesktopToolStyle("d");

        assertTrue(service().savePersonalInfo(vo, USER));

        ArgumentCaptor<PersonalInformation> captor = ArgumentCaptor.forClass(PersonalInformation.class);
        verify(repository).savePersonalInfo(captor.capture());
        verify(repository, never()).updatePersonalInfo(any());
        PersonalInformation saved = captor.getValue();
        assertEquals(USER, saved.getUserId());
        assertEquals("h", saved.getHomeType());
        assertEquals("hv", saved.getHomeTypeValue());
        assertEquals("d", saved.getDesktopToolStyle());
        assertEquals(USER, saved.getCreateBy());
        assertNotNull(saved.getCreateTime());
        assertNull(saved.getUpdateBy());
        assertNull(saved.getUpdateTime());
    }

    @Test
    void 个人信息_查询不存在返回null() {
        when(repository.findPersonalInfoByUserId(USER)).thenReturn(Optional.empty());

        assertNull(service().getPersonalInfo(USER));
    }

    @Test
    void 应用图标_新增落双审计且七字段逐一拷贝() {
        AppIconVO vo = new AppIconVO();
        vo.setName("图标");
        vo.setIconUrl("iu");
        vo.setBackgroundColor("#fff");
        vo.setJumpUrl("ju");
        vo.setOpenMode("blank");
        vo.setSortOrder(3);
        vo.setStatus(1);

        assertTrue(service().saveAppIcon(vo, USER));

        ArgumentCaptor<AppIcon> captor = ArgumentCaptor.forClass(AppIcon.class);
        verify(repository).saveAppIcon(captor.capture());
        verify(repository, never()).updateAppIcon(any());
        AppIcon saved = captor.getValue();
        assertNull(saved.getId());
        assertEquals("图标", saved.getName());
        assertEquals("iu", saved.getIconUrl());
        assertEquals("#fff", saved.getBackgroundColor());
        assertEquals("ju", saved.getJumpUrl());
        assertEquals("blank", saved.getOpenMode());
        assertEquals(3, saved.getSortOrder());
        assertEquals(1, saved.getStatus());
        assertEquals(USER, saved.getCreateBy());
        assertNotNull(saved.getCreateTime());
        assertEquals(USER, saved.getUpdateBy());
        assertNotNull(saved.getUpdateTime());
    }

    @Test
    void 应用图标_有ID走更新且不落创建审计() {
        AppIconVO vo = new AppIconVO();
        vo.setId(9L);
        vo.setName("n");

        assertTrue(service().saveAppIcon(vo, USER));

        ArgumentCaptor<AppIcon> captor = ArgumentCaptor.forClass(AppIcon.class);
        verify(repository).updateAppIcon(captor.capture());
        verify(repository, never()).saveAppIcon(any());
        AppIcon saved = captor.getValue();
        assertEquals(9L, saved.getId());
        assertNull(saved.getCreateBy());
        assertNull(saved.getCreateTime());
        assertEquals(USER, saved.getUpdateBy());
        assertNotNull(saved.getUpdateTime());
    }

    @Test
    void 应用图标_查询忽略入参条件以空实体查询() {
        AppIconVO query = new AppIconVO();
        query.setName("被忽略");
        AppIcon icon = new AppIcon();
        icon.setId(1L);
        icon.setName("n");
        icon.setSortOrder(2);
        when(repository.findAppIcons(any(AppIcon.class))).thenReturn(List.of(icon));

        List<AppIconVO> result = service().findAppIcons(query);

        ArgumentCaptor<AppIcon> captor = ArgumentCaptor.forClass(AppIcon.class);
        verify(repository).findAppIcons(captor.capture());
        assertNull(captor.getValue().getName());
        assertEquals(1, result.size());
        assertEquals("n", result.get(0).getName());
        assertEquals(2, result.get(0).getSortOrder());
    }

    @Test
    void 皮肤_空列表序列化为null_新增落创建审计() {
        CssSettingVO vo = new CssSettingVO();
        vo.setName("皮肤");
        vo.setUseMemberList(null);
        vo.setDepartmentList(new ArrayList<>());

        assertTrue(service().saveCssSetting(vo, USER));

        ArgumentCaptor<CssSetting> captor = ArgumentCaptor.forClass(CssSetting.class);
        verify(repository).saveCssSetting(captor.capture());
        CssSetting saved = captor.getValue();
        assertNull(saved.getId());
        assertEquals("皮肤", saved.getName());
        assertNull(saved.getUseMemberList());
        assertNull(saved.getDepartmentList());
        assertEquals(USER, saved.getCreateBy());
        assertNotNull(saved.getCreateTime());
        assertEquals(USER, saved.getUpdateBy());
        assertNotNull(saved.getUpdateTime());
    }

    @Test
    void 皮肤_有ID时不落创建审计且仍走saveCssSetting() throws Exception {
        CssSettingVO vo = new CssSettingVO();
        vo.setId(3L);
        vo.setName("皮肤B");
        vo.setUseMemberList(List.of(Map.of("userId", "u9")));

        assertTrue(service().saveCssSetting(vo, USER));

        ArgumentCaptor<CssSetting> captor = ArgumentCaptor.forClass(CssSetting.class);
        verify(repository).saveCssSetting(captor.capture());
        CssSetting saved = captor.getValue();
        assertEquals(3L, saved.getId());
        assertNull(saved.getCreateBy());
        assertNull(saved.getCreateTime());
        assertEquals(USER, saved.getUpdateBy());
        List<Map<String, Object>> members = readJsonList(saved.getUseMemberList());
        assertEquals(1, members.size());
        assertEquals("u9", members.get(0).get("userId"));
    }

    @Test
    void 皮肤列表_非法JSON降级为空列表_合法JSON正常解析() {
        CssSetting css = new CssSetting();
        css.setId(1L);
        css.setName("s");
        css.setUseMemberList("{bad");
        css.setDepartmentList("[{\"departmentId\":\"d1\"}]");
        when(repository.findCssSettings()).thenReturn(List.of(css));

        List<CssSettingVO> result = service().listCssSettings();

        assertEquals(1, result.size());
        assertTrue(result.get(0).getUseMemberList().isEmpty());
        assertEquals(1, result.get(0).getDepartmentList().size());
        assertEquals("d1", result.get(0).getDepartmentList().get(0).get("departmentId"));
    }

    // ==================== B 组 KV 列表 upsert / 删除语义 ====================

    @Test
    void 成员渠道_字符串与数字id视为同一项_替换首个匹配() throws Exception {
        when(kvRepository.findValue(KV_MEMBER_CHANNL))
                .thenReturn("[{\"id\":\"5\",\"type\":\"3\"},{\"id\":\"5\",\"type\":\"1\"}]");
        when(kvRepository.upsert(anyLong(), anyString(), anyString(), anyString(), anyString())).thenReturn(1);
        Map<String, Object> body = new HashMap<>();
        body.put("id", 5);
        body.put("type", "9");

        assertTrue(service().saveMemberChannl(body, USER));

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(kvRepository).upsert(anyLong(), eq(KV_MEMBER_CHANNL), json.capture(),
                eq("成员渠道权限配置"), eq(USER));
        List<Map<String, Object>> list = readJsonList(json.getValue());
        assertEquals(2, list.size());
        assertEquals("9", list.get(0).get("type"));
        assertEquals("1", list.get(1).get("type"));
    }

    @Test
    void 成员渠道_无id或空白id时生成雪花id追加() throws Exception {
        when(kvRepository.findValue(KV_MEMBER_CHANNL)).thenReturn("[]");
        when(kvRepository.upsert(anyLong(), anyString(), anyString(), anyString(), anyString())).thenReturn(1);
        Map<String, Object> noId = new HashMap<>();
        noId.put("type", "3");
        Map<String, Object> emptyId = new HashMap<>();
        emptyId.put("id", "");
        Map<String, Object> blankId = new HashMap<>();
        blankId.put("id", "   ");

        assertTrue(service().saveMemberChannl(noId, USER));
        assertTrue(service().saveMemberChannl(emptyId, USER));
        assertTrue(service().saveMemberChannl(blankId, USER));

        assertInstanceOf(Long.class, noId.get("id"));
        assertInstanceOf(Long.class, emptyId.get("id"));
        assertInstanceOf(Long.class, blankId.get("id"));
        verify(kvRepository, org.mockito.Mockito.times(3))
                .upsert(anyLong(), eq(KV_MEMBER_CHANNL), anyString(), eq("成员渠道权限配置"), eq(USER));
    }

    @Test
    void 成员渠道_携带id未命中时原样追加() throws Exception {
        when(kvRepository.findValue(KV_MEMBER_CHANNL)).thenReturn("[{\"id\":\"1\"}]");
        when(kvRepository.upsert(anyLong(), anyString(), anyString(), anyString(), anyString())).thenReturn(1);
        Map<String, Object> body = new HashMap<>();
        body.put("id", "2");

        assertTrue(service().saveMemberChannl(body, USER));

        assertEquals("2", body.get("id"));
        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(kvRepository).upsert(anyLong(), eq(KV_MEMBER_CHANNL), json.capture(), anyString(), eq(USER));
        assertEquals(2, readJsonList(json.getValue()).size());
    }

    @Test
    void 成员渠道_删除null_id返回false且不读KV() {
        assertFalse(service().delMemberChannl(null, USER));

        verify(kvRepository, never()).findValue(anyString());
        verify(kvRepository, never()).upsert(anyLong(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void 成员渠道_删除不存在目标返回true且不写KV() {
        when(kvRepository.findValue(KV_MEMBER_CHANNL)).thenReturn("[{\"id\":\"1\"}]");

        assertTrue(service().delMemberChannl("99", USER));

        verify(kvRepository, never()).upsert(anyLong(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void 成员渠道_删除命中时移除全部同id项并写回() throws Exception {
        when(kvRepository.findValue(KV_MEMBER_CHANNL))
                .thenReturn("[{\"id\":\"5\"},{\"id\":\"5\"},{\"id\":\"6\"}]");
        when(kvRepository.upsert(anyLong(), anyString(), anyString(), anyString(), anyString())).thenReturn(1);

        assertTrue(service().delMemberChannl("5", USER));

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(kvRepository).upsert(anyLong(), eq(KV_MEMBER_CHANNL), json.capture(), anyString(), eq(USER));
        List<Map<String, Object>> list = readJsonList(json.getValue());
        assertEquals(1, list.size());
        assertEquals("6", list.get(0).get("id"));
    }

    @Test
    void 通讯录_upsert替换与删除不存在语义同成员渠道() throws Exception {
        when(kvRepository.findValue(KV_ADDRESS)).thenReturn("[{\"id\":\"7\",\"type\":\"1\"}]");
        when(kvRepository.upsert(anyLong(), anyString(), anyString(), anyString(), anyString())).thenReturn(1);
        Map<String, Object> body = new HashMap<>();
        body.put("id", 7);
        body.put("type", "2");

        assertTrue(service().saveAddress(body, USER));

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(kvRepository).upsert(anyLong(), eq(KV_ADDRESS), json.capture(), eq("通讯录权限配置"), eq(USER));
        List<Map<String, Object>> list = readJsonList(json.getValue());
        assertEquals(1, list.size());
        assertEquals("2", list.get(0).get("type"));

        assertTrue(service().delAddress("404", USER));
        verify(kvRepository, org.mockito.Mockito.times(1))
                .upsert(anyLong(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void APP首页选项卡_键名与描述文案及删除null返回false() {
        when(kvRepository.findValue(KV_APP_INDEX)).thenReturn("[]");
        when(kvRepository.upsert(anyLong(), anyString(), anyString(), anyString(), anyString())).thenReturn(1);
        Map<String, Object> body = new HashMap<>();
        body.put("id", "1");

        assertTrue(service().saveAppIndex(body, USER));

        verify(kvRepository).upsert(anyLong(), eq(KV_APP_INDEX), anyString(), eq("APP首页选项卡配置"), eq(USER));
        assertFalse(service().dleAppIndex(null, USER));
    }

    @Test
    void 登录链接_键名与删除不存在视为已删除() {
        when(kvRepository.findValue(KV_LOGIN_URL)).thenReturn("[{\"id\":\"1\"}]");

        assertTrue(service().delLoginUrl("9", USER));

        verify(kvRepository, never()).upsert(anyLong(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void APP引导页_键名与upsert及删除写回() {
        when(kvRepository.findValue(KV_APP_URL_SETTING)).thenReturn("[{\"id\":\"1\"}]");
        when(kvRepository.upsert(anyLong(), anyString(), anyString(), anyString(), anyString())).thenReturn(1);
        Map<String, Object> body = new HashMap<>();
        body.put("id", "1");
        body.put("url", "u");

        assertTrue(service().saveAppUrlSettin(body, USER));
        verify(kvRepository).upsert(anyLong(), eq(KV_APP_URL_SETTING), anyString(), eq("APP引导页URL设置"), eq(USER));

        assertTrue(service().dleAppUrlSettin("1", USER));
        verify(kvRepository, org.mockito.Mockito.times(2))
                .upsert(anyLong(), eq(KV_APP_URL_SETTING), anyString(), eq("APP引导页URL设置"), eq(USER));
    }

    // ==================== 帮文库 / 工资合同档案 / KV 落库 ====================

    @Test
    void 帮文库_未配置返回空Map而非null() {
        when(kvRepository.findValue(KV_HELP_DOCS)).thenReturn(null);

        Map<String, Object> result = service().findHelpDocs();

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void 帮文库_非法JSON返回空Map() {
        when(kvRepository.findValue(KV_HELP_DOCS)).thenReturn("oops");

        assertTrue(service().findHelpDocs().isEmpty());
    }

    @Test
    void 帮文库_保存整份覆盖_null_body写空对象() {
        when(kvRepository.upsert(anyLong(), anyString(), anyString(), anyString(), anyString())).thenReturn(1);

        assertTrue(service().saveHelpDocs(null, USER));

        verify(kvRepository).upsert(anyLong(), eq(KV_HELP_DOCS), eq("{}"), eq("帮文库首页配置"), eq(USER));
    }

    @Test
    void 工资合同档案_保存键名与描述文案() {
        when(kvRepository.upsert(anyLong(), anyString(), anyString(), anyString(), anyString())).thenReturn(1);
        Map<String, Object> body = Map.of("a", 1);

        assertTrue(service().saveWaga(body, USER));
        assertTrue(service().saveContract(body, USER));
        assertTrue(service().saveRecord(body, USER));

        verify(kvRepository).upsert(anyLong(), eq(KV_WAGA), anyString(), eq("工资模块维护与监控人员配置"), eq(USER));
        verify(kvRepository).upsert(anyLong(), eq(KV_CONTRACT), anyString(), eq("合同模块维护与监控人员配置"), eq(USER));
        verify(kvRepository).upsert(anyLong(), eq(KV_RECORD), anyString(), eq("人事档案模块维护与监控人员配置"), eq(USER));
    }

    @Test
    void KV落库_影响行数0返回false杜绝假成功() {
        when(kvRepository.upsert(anyLong(), anyString(), anyString(), anyString(), anyString())).thenReturn(0);

        assertFalse(service().saveWaga(Map.of("a", 1), USER));
    }

    @Test
    void 删除首页设置与应用图标与皮肤_透传仓储结果() {
        when(repository.deleteIndexSetting(1L)).thenReturn(true);
        when(repository.deleteAppIcon(2L)).thenReturn(false);
        when(repository.deleteCssSetting(3L)).thenReturn(true);

        assertTrue(service().deleteIndexSetting(1L));
        assertFalse(service().deleteAppIcon(2L));
        assertTrue(service().deleteCssSetting(3L));
    }
}
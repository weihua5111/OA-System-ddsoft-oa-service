package org.flowengine.avue.application;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.avue.domain.model.entity.AvueConfig;
import org.flowengine.avue.domain.repository.AvueConfigRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.model.common.PageResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Avue 配置保存链路的服务层契约测试。
 * <p>
 * 意图：配置器是"整份覆盖式"保存，后端一旦放行脏数据或丢掉并发校验，坏的是库里已经生效的
 * 真实配置（加载即整页解析失败，且没有 UI 可以自救）。因此钉死四条边界：
 * ①optionJson 必须是合法 JSON 对象，否则拒写；②名称/描述按数据库列宽提前拦下，不让 PG 报 22001；
 * ③带版本号但命中 0 行 → 判定并发冲突（code=409），绝不放行覆盖；
 * ④未提交的字段不进 UPDATE，避免改个名称就重写整块 option_json。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
// 登录上下文在 setUp 里统一桩好：校验失败的用例不会走到它，严格模式下会被判为多余桩
@MockitoSettings(strictness = Strictness.LENIENT)
class AvueConfigApplicationServiceTest {

    private static final long CONFIG_ID = 2093907956876955649L;

    @Mock
    private AvueConfigRepository avueConfigRepository;

    private AvueConfigApplicationService service;

    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        service = new AvueConfigApplicationService(avueConfigRepository);
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("1001");
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    /** 库中已有的记录：版本 0，字段齐全 */
    private static AvueConfig existing() {
        AvueConfig config = new AvueConfig();
        config.setId(CONFIG_ID);
        config.setConfigName("旧名称");
        config.setConfigDesc("旧描述");
        config.setOptionJson("{\"column\":[]}");
        config.setStatus("0");
        config.setDelFlag("0");
        config.setVersion(0);
        return config;
    }

    @Test
    void update_应拒绝非法JSON() {
        when(avueConfigRepository.selectById(CONFIG_ID)).thenReturn(existing());

        AvueConfig request = new AvueConfig();
        request.setId(CONFIG_ID);
        request.setConfigName("名称");
        request.setOptionJson("{不是 JSON");

        ServiceException exception = assertThrows(ServiceException.class, () -> service.update(request));
        assertTrue(exception.getMessage().contains("不是合法的 JSON"), exception.getMessage());
        verify(avueConfigRepository, never()).updateWithVersion(any(), any());
    }

    @Test
    void update_应拒绝尾随垃圾的JSON() {
        when(avueConfigRepository.selectById(CONFIG_ID)).thenReturn(existing());

        AvueConfig request = new AvueConfig();
        request.setId(CONFIG_ID);
        // 前半段是合法对象，默认 readTree 会认；开启 FAIL_ON_TRAILING_TOKENS 后才能拦下
        request.setOptionJson("{\"column\":[]}{\"column\":[]}");

        ServiceException exception = assertThrows(ServiceException.class, () -> service.update(request));
        assertTrue(exception.getMessage().contains("不是合法的 JSON"), exception.getMessage());
    }

    @Test
    void update_应拒绝非对象JSON() {
        when(avueConfigRepository.selectById(CONFIG_ID)).thenReturn(existing());

        AvueConfig request = new AvueConfig();
        request.setId(CONFIG_ID);
        request.setConfigName("名称");
        request.setOptionJson("[]");

        ServiceException exception = assertThrows(ServiceException.class, () -> service.update(request));
        assertTrue(exception.getMessage().contains("必须是 JSON 对象"), exception.getMessage());
    }

    @Test
    void update_应在名称超长时提前拦截() {
        when(avueConfigRepository.selectById(CONFIG_ID)).thenReturn(existing());

        AvueConfig request = new AvueConfig();
        request.setId(CONFIG_ID);
        request.setConfigName("名".repeat(101));
        request.setOptionJson("{\"column\":[]}");

        ServiceException exception = assertThrows(ServiceException.class, () -> service.update(request));
        assertTrue(exception.getMessage().contains("配置名称过长"), exception.getMessage());
        verify(avueConfigRepository, never()).updateWithVersion(any(), any());
    }

    @Test
    void update_版本不匹配应判定并发冲突() {
        when(avueConfigRepository.selectById(CONFIG_ID)).thenReturn(existing());
        // 前端读到的是 0，但库里已被别人改成 1：条件更新命中 0 行
        when(avueConfigRepository.updateWithVersion(any(), eq(0))).thenReturn(0);

        AvueConfig request = new AvueConfig();
        request.setId(CONFIG_ID);
        request.setVersion(0);
        request.setConfigName("新名称");
        request.setOptionJson("{\"column\":[]}");

        ServiceException exception = assertThrows(ServiceException.class, () -> service.update(request));
        assertEquals(Integer.valueOf(409), exception.getCode());
        assertTrue(exception.getMessage().contains("已被其他人修改"), exception.getMessage());
    }

    @Test
    void update_成功时应只写提交过的列并回传新版本号() {
        when(avueConfigRepository.selectById(CONFIG_ID)).thenReturn(existing());
        when(avueConfigRepository.updateWithVersion(any(), eq(0))).thenReturn(1);

        AvueConfig request = new AvueConfig();
        request.setId(CONFIG_ID);
        request.setVersion(0);
        request.setConfigName("新名称");
        // 未提交 optionJson：期望不被写库

        Integer newVersion = service.update(request);

        assertEquals(Integer.valueOf(1), newVersion);
        ArgumentCaptor<AvueConfig> captor = ArgumentCaptor.forClass(AvueConfig.class);
        verify(avueConfigRepository).updateWithVersion(captor.capture(), eq(0));
        AvueConfig patch = captor.getValue();
        assertEquals("新名称", patch.getConfigName());
        assertNull(patch.getOptionJson(), "未提交的 option_json 不应进入 UPDATE");
        assertNull(patch.getConfigDesc(), "未提交的 config_desc 不应进入 UPDATE");
        assertEquals("1001", patch.getUpdateBy());
        assertNotNull(patch.getUpdateTime(), "更新时间必须由服务端生成");
    }

    @Test
    void update_未带版本号时应按无版本条件更新() {
        when(avueConfigRepository.selectById(CONFIG_ID)).thenReturn(existing());
        when(avueConfigRepository.updateWithVersion(any(), isNull())).thenReturn(1);

        AvueConfig request = new AvueConfig();
        request.setId(CONFIG_ID);
        request.setConfigName("新名称");

        assertEquals(Integer.valueOf(1), service.update(request));
        ArgumentCaptor<AvueConfig> captor = ArgumentCaptor.forClass(AvueConfig.class);
        verify(avueConfigRepository).updateWithVersion(captor.capture(), isNull());
        assertNull(captor.getValue().getVersion(), "patch 不应自己带版本号，版本比较由仓储条件完成");
    }

    @Test
    void selectPage_应收敛超大pageSize() {
        // M4 avue 批端口纯化：仓储回显收到的分页参数（等价于原 thenAnswer 回显 IPage）
        when(avueConfigRepository.selectPage(anyInt(), anyInt(), any(), any())).thenAnswer(
                invocation -> PageResult.of(java.util.List.of(), 0L,
                        invocation.getArgument(0), invocation.getArgument(1)));

        IPage<AvueConfig> page = service.selectPage(1, 100000, null, null);

        assertEquals(1000, page.getSize(), "pageSize 超过上限必须收敛，否则一次请求可拉全表");
    }

    @Test
    void selectPage_应容错非法分页入参() {
        when(avueConfigRepository.selectPage(anyInt(), anyInt(), any(), any())).thenAnswer(
                invocation -> PageResult.of(java.util.List.of(), 0L,
                        invocation.getArgument(0), invocation.getArgument(1)));

        IPage<AvueConfig> page = service.selectPage(-1, 0, null, null);

        assertEquals(1, page.getCurrent());
        assertEquals(10, page.getSize());
    }

    @Test
    void insert_应拒绝超限的配置内容() {
        AvueConfig request = new AvueConfig();
        request.setConfigName("名称");
        // 1048576 字符上限 +1，长度检查先于 JSON 解析，构成合法对象也要被拦
        request.setOptionJson("{\"a\":\"" + "x".repeat(1024 * 1024) + "\"}");

        ServiceException exception = assertThrows(ServiceException.class, () -> service.insert(request));
        assertTrue(exception.getMessage().contains("配置内容过大"), exception.getMessage());
        verify(avueConfigRepository, never()).insert(any());
    }

    @Test
    void insert_成功时应写入初始版本号() {
        AvueConfig request = new AvueConfig();
        request.setConfigName("名称");
        request.setOptionJson("{\"column\":[]}");

        service.insert(request);

        assertEquals(Integer.valueOf(0), request.getVersion());
        assertEquals("1001", request.getCreateBy());
        assertEquals("0", request.getDelFlag());
        ArgumentCaptor<AvueConfig> captor = ArgumentCaptor.forClass(AvueConfig.class);
        verify(avueConfigRepository).insert(captor.capture());
        assertEquals(Integer.valueOf(0), captor.getValue().getVersion());
    }
}

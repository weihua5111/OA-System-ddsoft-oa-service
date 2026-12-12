package org.flowengine.workflow.web.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.application.workflow.service.ExternalUseService;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.invocation.Invocation;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.flowengine.workflow.web.controller.ControllerContractSupport.bind;
import static org.flowengine.workflow.web.controller.ControllerContractSupport.invoke;
import static org.flowengine.workflow.web.controller.ControllerContractSupport.method;
import static org.flowengine.workflow.web.controller.ControllerContractSupport.prodStyleMapper;
import static org.flowengine.workflow.web.controller.ControllerContractSupport.prop;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * ExternalUseController.saveConfig 契约锁定（wfapi1 重构前先写先绿，op1 同口径）。
 *
 * <p>绑定目标类型取自方法签名反射，不写死 PO/DTO 类名；委托核验走
 * mockingDetails 调用记录（不依赖重载参数类型）——@RequestBody 由
 * ExternalConfigPO 改绑等价 DTO 后本测试一字不改复验同一契约。
 *
 * <p>锁点：15 字段集与类型、生产语义 JSON 绑定值逐字到达服务入参、
 * 管理员守卫文案、成功响应「保存成功」、未知字段忽略。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ExternalUseController 保存外部配置契约")
@Tag("dev")
class ExternalUseControllerSaveConfigLockTest {

    @Mock
    private ExternalUseService externalUseService;

    @InjectMocks
    private ExternalUseController controller;

    /** 与 ExternalConfigPO 字段集逐字一致的期望口径（类型替换前后不变） */
    private static final Map<String, Class<?>> EXPECTED_FIELDS = new LinkedHashMap<>();

    static {
        EXPECTED_FIELDS.put("configId", String.class);
        EXPECTED_FIELDS.put("externalSystem", String.class);
        EXPECTED_FIELDS.put("apiKey", String.class);
        EXPECTED_FIELDS.put("secretKey", String.class);
        EXPECTED_FIELDS.put("callbackUrl", String.class);
        EXPECTED_FIELDS.put("authType", String.class);
        EXPECTED_FIELDS.put("allowedProcIds", String.class);
        EXPECTED_FIELDS.put("enabled", Integer.class);
        EXPECTED_FIELDS.put("status", Integer.class);
        EXPECTED_FIELDS.put("description", String.class);
        EXPECTED_FIELDS.put("delFlag", Integer.class);
        EXPECTED_FIELDS.put("createTime", LocalDateTime.class);
        EXPECTED_FIELDS.put("updateTime", LocalDateTime.class);
        EXPECTED_FIELDS.put("createBy", String.class);
        EXPECTED_FIELDS.put("updateBy", String.class);
    }

    private static final String FULL_JSON = "{"
            + "\"configId\":\"cfg-1\","
            + "\"externalSystem\":\"sysA\","
            + "\"apiKey\":\"ak\","
            + "\"secretKey\":\"sk\","
            + "\"callbackUrl\":\"http://cb\","
            + "\"authType\":\"api_key\","
            + "\"allowedProcIds\":\"[\\\"p1\\\"]\","
            + "\"enabled\":\"1\","
            + "\"status\":\"2\","
            + "\"description\":\"desc\","
            + "\"delFlag\":\"0\","
            + "\"createTime\":\"2026-12-12 10:00:00\","
            + "\"updateTime\":\"2026-12-13 11:00:00\","
            + "\"createBy\":\"u1\","
            + "\"updateBy\":\"u2\""
            + "}";

    private static Method saveConfigMethod() {
        return method(ExternalUseController.class, "saveConfig");
    }

    /** 取服务上唯一一次 saveConfig 调用的入参（不依赖重载参数类型） */
    private Object capturedSaveConfigArg() {
        List<Object> args = new java.util.ArrayList<>();
        for (Invocation inv : Mockito.mockingDetails(externalUseService).getInvocations()) {
            if (inv.getMethod().getName().equals("saveConfig")) {
                args.add(inv.getArguments()[0]);
            }
        }
        assertThat(args).as("saveConfig 必须恰好被调用一次").hasSize(1);
        return args.get(0);
    }

    @Test
    @DisplayName("绑定类型必须携带与 PO 逐字一致的 15 个实例字段（名称+类型+顺序）")
    void 绑定类型字段集锁定() {
        Class<?> bound = saveConfigMethod().getParameterTypes()[0];
        Map<String, Class<?>> actual = new LinkedHashMap<>();
        for (java.lang.reflect.Field f : bound.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()) {
                actual.put(f.getName(), f.getType());
            }
        }
        assertThat(actual).isEqualTo(EXPECTED_FIELDS);
    }

    @Test
    @DisplayName("生产语义 JSON 全字段绑定后逐字到达服务入参")
    void 全字段绑定值到达服务() throws Throwable {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            ObjectMapper om = prodStyleMapper();
            Object bound = bind(om, saveConfigMethod(), 0, FULL_JSON);
            R<?> r = invoke(saveConfigMethod(), controller, bound);
            assertThat(r.getCode()).isEqualTo(200);
            assertThat(r.getMsg()).isEqualTo("保存成功");
            assertThat(r.getData()).isNull();

            Object arg = capturedSaveConfigArg();
            assertThat(prop(arg, "configId")).isEqualTo("cfg-1");
            assertThat(prop(arg, "externalSystem")).isEqualTo("sysA");
            assertThat(prop(arg, "apiKey")).isEqualTo("ak");
            assertThat(prop(arg, "secretKey")).isEqualTo("sk");
            assertThat(prop(arg, "callbackUrl")).isEqualTo("http://cb");
            assertThat(prop(arg, "authType")).isEqualTo("api_key");
            assertThat(prop(arg, "allowedProcIds")).isEqualTo("[\"p1\"]");
            assertThat(prop(arg, "enabled")).isEqualTo(1);
            assertThat(prop(arg, "status")).isEqualTo(2);
            assertThat(prop(arg, "description")).isEqualTo("desc");
            assertThat(prop(arg, "delFlag")).isEqualTo(0);
            assertThat(prop(arg, "createTime")).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0, 0));
            assertThat(prop(arg, "updateTime")).isEqualTo(LocalDateTime.of(2026, 12, 13, 11, 0, 0));
            assertThat(prop(arg, "createBy")).isEqualTo("u1");
            assertThat(prop(arg, "updateBy")).isEqualTo("u2");
        }
    }

    @Test
    @DisplayName("非管理员抛 403 文案且不触碰服务")
    void 非管理员守卫() throws Exception {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(false);
            ObjectMapper om = prodStyleMapper();
            Object bound = om.readValue(FULL_JSON, saveConfigMethod().getParameterTypes()[0]);
            assertThatThrownBy(() -> invoke(saveConfigMethod(), controller, bound))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .hasMessage("无权限管理外部接入配置，请联系管理员");
            verifyNoInteractions(externalUseService);
        }
    }

    @Test
    @DisplayName("未知 JSON 字段被忽略，已知字段照常绑定")
    void 未知字段忽略() throws Throwable {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            ObjectMapper om = prodStyleMapper();
            String json = "{\"externalSystem\":\"sysB\",\"unknownKey\":\"x\"}";
            Object bound = bind(om, saveConfigMethod(), 0, json);
            invoke(saveConfigMethod(), controller, bound);
            Object arg = capturedSaveConfigArg();
            assertThat(prop(arg, "externalSystem")).isEqualTo("sysB");
            assertThat(prop(arg, "configId")).isNull();
        }
    }

    @Test
    @DisplayName("空 JSON 对象绑定为全 null 字段并照常委托")
    void 空JSON全null委托() throws Throwable {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            ObjectMapper om = prodStyleMapper();
            Object bound = bind(om, saveConfigMethod(), 0, "{}");
            invoke(saveConfigMethod(), controller, bound);
            Object arg = capturedSaveConfigArg();
            for (String name : EXPECTED_FIELDS.keySet()) {
                assertThat(prop(arg, name)).as("字段 %s 应为 null", name).isNull();
            }
        }
    }
}
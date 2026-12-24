package org.flowengine.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import org.flowengine.common.web.handler.GlobalExceptionHandler;
import org.flowengine.system.domain.SysD3Confirmation;
import org.flowengine.system.service.impl.D3ConfirmationStore;
import org.flowengine.system.service.impl.D3SecuritySupport;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** D3 控制器 MockMvc 硬化：11 个切片的真实 HTTP 路由、JSON 契约、入参校验与权限注解全覆盖。 */
@Tag("dev")
@Tag("local")
class D3ControllerMockMvcTest {

    record Slice(String code, String cls, String route, String permQuery, String permWrite, String permAct) {}

    static Stream<Slice> slices() {
        return Stream.of(
            new Slice("D3-01-03", "D3WfAiOrchestration", "/d3/wf-ai-orch", "ai:workflow:list", "ai:workflow:add", "ai:workflow:publish"),
            new Slice("D3-02-01", "D3FormDesign", "/d3/form-design", "oa:formTemplate:list", "form:design:edit", "oa:formTemplate:publish"),
            new Slice("D3-02-02", "D3FormFieldPerm", "/d3/form-perm", "formdata:field:list", "formdata:field:edit", "formdata:data:query"),
            new Slice("D3-03-01", "D3SuperFormInstance", "/d3/superform", "formdata:data:query", "formdata:field:list", "formdata:field:edit"),
            new Slice("D3-04-01", "D3AvueConfig", "/d3/avue-config", "avue:config:query", "avue:config:edit", "avue:migration:execute"),
            new Slice("D3-05-01", "D3StudioProject", "/d3/studio-project", "studio:template:list", "studio:template:save", "studio:template:save"),
            new Slice("D3-05-02", "D3StudioAiGen", "/d3/studio-ai", "studio:template:list", "studio:template:save", "ai:skill:publish"),
            new Slice("D3-06-01", "D3TeableApp", "/d3/teable-app", "teable:base:query", "teable:table:add", "teable:record:add"),
            new Slice("D3-07-01", "D3QueryDefinition", "/d3/query-def", "dataquery:manage:list", "dataquery:manage:add", "database:sql:execute"),
            new Slice("D3-08-01", "D3OfficeDocument", "/d3/office-doc", "workbench:file:list", "workbench:file:save", "oa:formTemplate:publish"),
            new Slice("D3-09-01", "D3DesktopSync", "/d3/desktop-sync", "system:desktop:query", "system:desktop:edit", "system:desktop:list")
        );
    }

    private static Object newController(Slice s) throws Exception {
        Class<?> ctrl = Class.forName("org.flowengine.system.controller.system." + s.cls() + "GovernanceController");
        Constructor<?> ctor = ctrl.getDeclaredConstructors()[0];
        Object[] args = new Object[ctor.getParameterCount()];
        for (int i = 0; i < args.length; i++) {
            Class<?> type = ctor.getParameterTypes()[i];
            Object dep = mock(type);
            if (type == D3ConfirmationStore.class) {
                SysD3Confirmation c = new SysD3Confirmation();
                c.setToken("tok-" + s.code());
                when(((D3ConfirmationStore) dep).issue(any(), any(), any(), any(), any(), any(), any()))
                        .thenReturn(c);
            } else if (type == D3SecuritySupport.class) {
                when(((D3SecuritySupport) dep).confirmDigest(any(), any(), any(), any())).thenReturn("digest-1");
            }
            args[i] = dep;
        }
        return ctor.newInstance(args);
    }

    private static Method methodOf(Class<?> cls, String name) throws Exception {
        for (Method m : cls.getDeclaredMethods()) {
            if (m.getName().equals(name)) return m;
        }
        throw new AssertionError(cls.getName() + " missing method " + name);
    }

    private static void assertPermission(Class<?> cls, String method, String perm) throws Exception {
        SaCheckPermission ann = methodOf(cls, method).getAnnotation(SaCheckPermission.class);
        assertNotNull(ann, cls.getSimpleName() + "." + method + " missing @SaCheckPermission");
        assertEquals(perm, ann.value()[0], cls.getSimpleName() + "." + method + " permission mismatch");
    }

    @ParameterizedTest
    @MethodSource("slices")
    void sliceShouldBindHttpRoutesValidateParamsAndEnforcePermissions(Slice s) throws Exception {
        Object ctrl = newController(s);
        Class<?> cls = ctrl.getClass();
        MockMvc mvc = MockMvcBuilders.standaloneSetup(ctrl)
                .setControllerAdvice(new GlobalExceptionHandler()).build();

        assertEquals(s.route(), cls.getAnnotation(RequestMapping.class).value()[0]);
        assertPermission(cls, "list", s.permQuery());
        assertPermission(cls, "save", s.permWrite());
        assertPermission(cls, "confirm", s.permAct());
        assertPermission(cls, "act", s.permAct());

        mvc.perform(get(s.route() + "/list"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        mvc.perform(post(s.route() + "/save").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bizKey\":\"k-" + s.code() + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        mvc.perform(post(s.route() + "/save").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(jsonPath("$.msg", containsString("D3_PARAM_INVALID")));
        mvc.perform(post(s.route() + "/act").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"not-a-number\",\"action\":\"addRecord\"}"))
                .andExpect(jsonPath("$.msg", containsString("D3_PARAM_INVALID")));
        mvc.perform(post(s.route() + "/confirm").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"addRecord\",\"id\":\"1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.confirmToken").value("tok-" + s.code()));
        mvc.perform(post(s.route() + "/confirm").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"addRecord\"}"))
                .andExpect(jsonPath("$.msg", containsString("D3_PARAM_INVALID")));
    }
}

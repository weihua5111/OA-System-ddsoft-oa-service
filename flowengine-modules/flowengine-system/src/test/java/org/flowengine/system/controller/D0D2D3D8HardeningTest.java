package org.flowengine.system.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.web.handler.GlobalExceptionHandler;
import org.flowengine.system.controller.monitor.OpsGovernanceController;
import org.flowengine.system.controller.system.*;
import org.flowengine.system.domain.SysD3Confirmation;
import org.flowengine.system.domain.SysD8ContentGovernance;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD2AiProjectionMapper;
import org.flowengine.system.mapper.SysD3ConfirmationMapper;
import org.flowengine.system.mapper.SysD8ContentGovernanceMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.service.D2BusinessDelegate;
import org.flowengine.system.service.impl.*;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** D0/D2/D3/D8 生产级硬化回归：事务边界、Outbox 一致性、权限注解、状态机与异常映射。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D0D2D3D8HardeningTest {

    @Mock SysEventOutboxMapper outboxMapper;
    @Mock SysD2AiProjectionMapper projectionMapper;
    @Mock SysD3ConfirmationMapper confirmationMapper;
    @Mock SysD8ContentGovernanceMapper contentMapper;

    @BeforeAll
    static void initLambdaCache() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
            SysD3Confirmation.class);
    }

    @Test
    void outboxEnvelopeMustShareEventIdAndCorrelationIdAcrossD2D3D8() throws Exception {
        ObjectMapper json = new ObjectMapper();
        @SuppressWarnings("unchecked")
        ObjectProvider<D2BusinessDelegate> provider = mock(ObjectProvider.class);
        D2ActionSupport d2 = new D2ActionSupport(outboxMapper, projectionMapper, json, provider);
        D3ActionSupport d3 = new D3ActionSupport(outboxMapper, json);
        D8ActionSupport d8 = new D8ActionSupport(outboxMapper, json);

        d2.appendEvent("D2Event", "Agg", "1", "000000", Map.of("k", "v"));
        d3.appendEvent("D3Event", "Agg", "1", "000000", Map.of("k", "v"));
        d8.appendEvent("D8Event", "Agg", "1", "000000", Map.of("k", "v"));

        ArgumentCaptor<SysEventOutbox> captor = ArgumentCaptor.forClass(SysEventOutbox.class);
        verify(outboxMapper, times(2)).insert(captor.capture());
        ArgumentCaptor<SysEventOutbox> d3Captor = ArgumentCaptor.forClass(SysEventOutbox.class);
        verify(outboxMapper).insertJsonb(d3Captor.capture());
        List<SysEventOutbox> rows = new ArrayList<>(captor.getAllValues());
        rows.add(d3Captor.getValue());
        assertEquals(3, rows.size());
        for (SysEventOutbox row : rows) {
            JsonNode payload = json.readTree(row.getPayload());
            assertEquals(row.getEventId(), payload.path("eventId").asText(), "eventId 必须与 Outbox 行一致");
            assertEquals(row.getCorrelationId(), payload.path("correlationId").asText(), "correlationId 必须一致");
            assertFalse(row.getEventId().isBlank());
            assertFalse(row.getCorrelationId().isBlank());
        }
    }

    @Test
    void d8AndD0WriteServicesMustDeclareRollbackTransactions() {
        assertTx(D8ContentActionService.class, "draft", "review");
        assertTx(D8CommunityActionService.class, "moderate", "appeal", "adjustPoints");
        assertTx(D8QaActionService.class, "draft", "adopt");
        assertTx(D8ExamActionService.class, "aiGrade", "reviewScore", "flagCheat");
        assertTx(D8KnowledgeActionService.class, "draft", "register", "expire");
        assertTx(ConfigGovernanceActionService.class, "createConfig", "updateConfig", "deleteConfigs", "rollback");
        assertTx(NoticeGovernanceActionService.class, "publish", "update", "remove");
        assertTx(FileGovernanceActionService.class, "upload", "recycle", "restore", "purge");
        assertTx(ClientReleaseActionService.class, "publish", "rollback");
        assertTx(OpenApiGovernanceActionService.class, "issue", "rotate", "revoke");
    }

    @Test
    void governanceWriteEndpointsMustDeclarePermissionOrLoginBoundary() {
        List<Class<?>> controllers = List.of(
            OpsGovernanceController.class, ClientReleaseController.class, OpenApiGovernanceController.class,
            SearchGovernanceController.class,
            D2CollabTaskLifecycleGovernanceController.class, D2ExamLearningGovernanceController.class,
            D2FileAssetGovernanceController.class, D2ImGovernanceController.class, D2InfoContentGovernanceController.class,
            D2MeetingGovernanceController.class, D2NoticeGovernanceController.class, D2PersonalSpaceGovernanceController.class,
            D2QaCommunityGovernanceController.class, D2RoomBookingGovernanceController.class, D2ScheduleGovernanceController.class,
            D2WorkbenchGovernanceController.class,
            D3AvueConfigGovernanceController.class, D3DesktopSyncGovernanceController.class, D3FormDesignGovernanceController.class,
            D3FormFieldPermGovernanceController.class, D3OfficeDocumentGovernanceController.class, D3QueryDefinitionGovernanceController.class,
            D3StudioAiGenGovernanceController.class, D3StudioProjectGovernanceController.class, D3SuperFormInstanceGovernanceController.class,
            D3TeableAppGovernanceController.class, D3WfAiOrchestrationGovernanceController.class, D3WorkflowInstanceGovernanceController.class,
            D3WorkflowModelGovernanceController.class,
            D8CommunityGovernanceController.class, D8ContentGovernanceController.class, D8ExamGovernanceController.class,
            D8KnowledgeGovernanceController.class, D8QaGovernanceController.class);
        int checked = 0;
        for (Class<?> controller : controllers) {
            boolean classLogin = controller.isAnnotationPresent(SaCheckLogin.class);
            for (Method method : controller.getDeclaredMethods()) {
                if (method.isAnnotationPresent(PostMapping.class) || method.isAnnotationPresent(PutMapping.class)
                    || method.isAnnotationPresent(DeleteMapping.class) || method.isAnnotationPresent(PatchMapping.class)) {
                    checked++;
                    assertTrue(classLogin || method.isAnnotationPresent(SaCheckPermission.class),
                        controller.getSimpleName() + "." + method.getName() + " 缺少权限/登录边界");
                }
            }
        }
        assertTrue(checked >= 60, "治理写端点数异常偏少: " + checked);
    }

    @Test
    void d8ContentOfflineMustOnlyApplyToPublishedContent() {
        SysD8ContentGovernance row = new SysD8ContentGovernance();
        row.setId(9L);
        row.setTenantId("000000");
        row.setContentType("ARTICLE");
        row.setTitle("草稿");
        row.setStatus("DRAFT");
        when(contentMapper.selectById(9L)).thenReturn(row);
        D8ContentActionService service = new D8ContentActionService(contentMapper,
            new D8ActionSupport(outboxMapper, new ObjectMapper()));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            LoginUser user = new LoginUser();
            user.setUserId(1L);
            user.setTenantId("000000");
            user.setMenuPermission(Set.of("system:notice:edit"));
            login.when(LoginHelper::getLoginUser).thenReturn(user);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                () -> service.review(9L, "OFFLINE", "下线草稿", false));
            assertTrue(ex.getMessage().contains("D8_CONTENT_STATE_INVALID"));
            verify(contentMapper, never()).updateById(any(SysD8ContentGovernance.class));
        }
    }

    @Test
    void confirmationConsumeMustRejectConcurrentWinnerAndNonceReplay() {
        D3ConfirmationStore store = new D3ConfirmationStore(confirmationMapper, mock(D3SecuritySupport.class));
        SysD3Confirmation row = new SysD3Confirmation();
        row.setId(1L);
        row.setTenantId("000000");
        row.setToken("tok");
        row.setAction("delete");
        row.setAggregateType("D3OfficeDocument");
        row.setAggregateId("9");
        row.setPayloadDigest("digest");
        row.setStatus("ISSUED");
        row.setIssuedBy(7L);
        row.setExpiresAt(LocalDateTime.now().plusMinutes(1));
        when(confirmationMapper.selectOne(any())).thenReturn(row);
        when(confirmationMapper.update(any(), any())).thenReturn(0);
        ServiceException race = assertThrows(ServiceException.class,
            () -> store.consume("000000", "tok", "delete", "D3OfficeDocument", "9", "digest", 7L));
        assertTrue(race.getMessage().contains("D3_CONFIRM_RACE"));

        when(confirmationMapper.insert(any(SysD3Confirmation.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException replay = assertThrows(ServiceException.class,
            () -> store.consumeReplayNonce("000000", "nonce-1"));
        assertTrue(replay.getMessage().contains("D3_NONCE_REPLAY"));

        when(confirmationMapper.insert(any(SysD3Confirmation.class))).thenThrow(new IllegalStateException("db-down"));
        IllegalStateException dbDown = assertThrows(IllegalStateException.class,
            () -> store.consumeReplayNonce("000000", "nonce-2"));
        assertEquals("db-down", dbDown.getMessage());
    }

    @Test
    void numberFormatExceptionShouldMapTo400BusinessEnvelope() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new NumberProbeController())
            .setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(post("/probe/number").contentType(MediaType.APPLICATION_JSON).content("{\"id\":\"abc\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(400));
        mvc.perform(post("/probe/number").contentType(MediaType.APPLICATION_JSON).content("{\"id\":\"123\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").value(123));
    }

    private static void assertTx(Class<?> type, String... methodNames) {
        for (String name : methodNames) {
            boolean found = false;
            for (Method method : type.getDeclaredMethods()) {
                if (!method.getName().equals(name)) {
                    continue;
                }
                Transactional tx = method.getAnnotation(Transactional.class);
                if (tx == null) {
                    tx = type.getAnnotation(Transactional.class);
                }
                if (tx != null && tx.rollbackFor().length > 0) {
                    found = true;
                    break;
                }
            }
            assertTrue(found, type.getSimpleName() + "." + name + " 缺少 @Transactional(rollbackFor=Exception.class)");
        }
    }

    @RestController
    static class NumberProbeController {
        @PostMapping("/probe/number")
        public R<Long> number(@RequestBody Map<String, Object> body) {
            return R.ok(Long.valueOf(String.valueOf(body.get("id"))));
        }
    }
}
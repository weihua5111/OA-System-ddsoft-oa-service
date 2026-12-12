package org.flowengine.workflow.web.controller;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.DmnEngineService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * DmnController 委托与异常文案行为锁定（wfapi1 重构前先写先绿）。
 *
 * <p>锁点：管理员守卫文案、IllegalArgumentException 原文透传、
 * RuntimeException 前缀文案、成功响应 msg/data——改绑 domain 端口后断言一字不改复验。
 * 服务实现类加 implements 端口后 Mockito mock 仍可按原类型注入，本测试无需改动。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("DmnController 委托与异常文案")
@Tag("dev")
class DmnControllerBehaviorLockTest {

    @Mock
    private DmnEngineService dmnEngineService;

    @InjectMocks
    private DmnController controller;

    private static DmnController.DmnDeployDTO deployDto() {
        DmnController.DmnDeployDTO dto = new DmnController.DmnDeployDTO();
        dto.setDmnXml("<xml/>");
        dto.setName("决策表");
        return dto;
    }

    private static DmnController.DmnExecuteDTO executeDto() {
        DmnController.DmnExecuteDTO dto = new DmnController.DmnExecuteDTO();
        dto.setDecisionKey("dk");
        dto.setVariables(Map.of("a", 1));
        return dto;
    }

    @Test
    @DisplayName("engineInfo 原样委托并返回数据")
    void engineInfo委托() {
        Map<String, Object> info = Map.of("engine", "dmn");
        when(dmnEngineService.getEngineInfo()).thenReturn(info);
        R<?> r = controller.engineInfo();
        assertThat(r.getCode()).isEqualTo(200);
        assertThat(r.getData()).isSameAs(info);
    }

    @Test
    @DisplayName("deploy 成功时 msg 为「DMN 部署成功」且 data 为引擎结果")
    void deploy成功文案() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            Map<String, Object> result = Map.of("id", "d1");
            when(dmnEngineService.deployDmn("<xml/>", "决策表")).thenReturn(result);
            R<?> r = controller.deploy(deployDto());
            assertThat(r.getCode()).isEqualTo(200);
            assertThat(r.getMsg()).isEqualTo("DMN 部署成功");
            assertThat(r.getData()).isSameAs(result);
        }
    }

    @Test
    @DisplayName("deploy 非管理员抛 403 文案且不触碰引擎")
    void deploy非管理员守卫() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThatThrownBy(() -> controller.deploy(deployDto()))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .hasMessage("无权限管理 DMN 决策表，请联系管理员");
            verifyNoInteractions(dmnEngineService);
        }
    }

    @Test
    @DisplayName("deploy IllegalArgumentException 原文透传为失败 msg")
    void deploy参数异常原文() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            when(dmnEngineService.deployDmn("<xml/>", "决策表"))
                    .thenThrow(new IllegalArgumentException("DMN XML 不能为空"));
            R<?> r = controller.deploy(deployDto());
            assertThat(r.getCode()).isEqualTo(500);
            assertThat(r.getMsg()).isEqualTo("DMN XML 不能为空");
        }
    }

    @Test
    @DisplayName("deploy RuntimeException 加前缀「DMN 部署失败: 」")
    void deploy运行异常前缀() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            when(dmnEngineService.deployDmn("<xml/>", "决策表"))
                    .thenThrow(new IllegalStateException("boom"));
            R<?> r = controller.deploy(deployDto());
            assertThat(r.getCode()).isEqualTo(500);
            assertThat(r.getMsg()).isEqualTo("DMN 部署失败: boom");
        }
    }

    @Test
    @DisplayName("listDecisions 透传 keyLike（含 null）")
    void listDecisions透传() {
        List<Map<String, Object>> list = List.of(Map.of("key", "k"));
        when(dmnEngineService.listDecisions(null)).thenReturn(list);
        assertThat(controller.listDecisions(null).getData()).isSameAs(list);
        verify(dmnEngineService).listDecisions(null);
    }

    @Test
    @DisplayName("getDecisionByKey 未命中时失败文案「决策不存在: key」")
    void getDecisionByKey未命中() {
        when(dmnEngineService.getDecisionByKey("k")).thenReturn(null);
        R<?> r = controller.getDecisionByKey("k");
        assertThat(r.getCode()).isEqualTo(500);
        assertThat(r.getMsg()).isEqualTo("决策不存在: k");
    }

    @Test
    @DisplayName("execute 单结果委托 executeDecisionWithSingleResult")
    void execute单结果委托() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            Map<String, Object> result = Map.of("out", "v");
            when(dmnEngineService.executeDecisionWithSingleResult("dk", Map.of("a", 1))).thenReturn(result);
            R<?> r = controller.execute(executeDto());
            assertThat(r.getData()).isSameAs(result);
        }
    }

    @Test
    @DisplayName("executeList 委托 executeDecision 且 IllegalArgumentException 原文透传")
    void executeList异常原文() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            when(dmnEngineService.executeDecision("dk", Map.of("a", 1)))
                    .thenThrow(new IllegalArgumentException("决策不存在"));
            R<?> r = controller.executeList(executeDto());
            assertThat(r.getMsg()).isEqualTo("决策不存在");
        }
    }

    @Test
    @DisplayName("execute 非管理员抛 403 文案「无权限管理 DMN 决策表，请联系管理员」")
    void execute非管理员守卫() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThatThrownBy(() -> controller.execute(executeDto()))
                    .hasMessage("无权限管理 DMN 决策表，请联系管理员");
            assertThatThrownBy(() -> controller.executeList(executeDto()))
                    .hasMessage("无权限管理 DMN 决策表，请联系管理员");
            verifyNoInteractions(dmnEngineService);
        }
    }

    @Test
    @DisplayName("deleteDeployment 成功 msg「DMN 部署已删除」data 为 deploymentId")
    void deleteDeployment成功文案() {
        try (MockedStatic<SecurityUtils> sec = mockStatic(SecurityUtils.class)) {
            sec.when(SecurityUtils::isAdmin).thenReturn(true);
            R<?> r = controller.deleteDeployment("dep-1");
            assertThat(r.getMsg()).isEqualTo("DMN 部署已删除");
            assertThat(r.getData()).isEqualTo("dep-1");
            verify(dmnEngineService).deleteDeployment("dep-1");
        }
    }

    @Test
    @DisplayName("listDeployments 原样委托")
    void listDeployments委托() {
        List<Map<String, Object>> list = List.of(Map.of("id", "d"));
        when(dmnEngineService.listDeployments()).thenReturn(list);
        assertThat(controller.listDeployments().getData()).isSameAs(list);
    }
}
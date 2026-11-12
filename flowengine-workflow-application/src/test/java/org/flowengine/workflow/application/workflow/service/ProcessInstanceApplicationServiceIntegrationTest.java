package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceQueryDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceSelectorDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.application.workflow.dto.SaveDraftCallbackDTO;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ProcessInstanceApplicationService 集成测试
 * 验证 Facade 模式下各个服务的协作
 * 
 * 开发时间：2026-09-05
 * 作者：陈伟华
 */
@SpringBootTest
@ActiveProfiles("test")
@Tag("dev")
@Tag("local")
@org.junit.jupiter.api.Disabled("整站集成测试：需要 PG/Redis/Flowable 与全部模块装配，"
        + "且本库模块无 @SpringBootConfiguration（启动类在 flowengine-server），"
        + "裸 @SpringBootTest 在单测门禁里必然 initializationError。"
        + "待迁入 server 模块的集成测试环境（testcontainers/专用 profile）后再启用。")
class ProcessInstanceApplicationServiceIntegrationTest {

    @Autowired
    private ProcessInstanceApplicationService applicationService;

    @Test
    void testQueryPage_EmptyResult() {
        // 测试分页查询 - 空结果
        ProcessInstanceQueryDTO query = new ProcessInstanceQueryDTO();
        query.setPageNum(1);
        query.setPageSize(10);

        List<InstInfoVO> result = applicationService.queryPage(query);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void testCountByQuery_Zero() {
        // 测试统计查询 - 零结果
        ProcessInstanceQueryDTO query = new ProcessInstanceQueryDTO();
        query.setProcKey("non-existent-process");

        long result = applicationService.countByQuery(query);

        assertEquals(0, result);
    }

    @Test
    void testQueryMonitorPage_EmptyResult() {
        // 测试监控列表查询 - 空结果
        Map<String, Object> result = applicationService.queryMonitorPage(
                "cat-001", "test", "SN001", "1", "2026-01-01", "2026-12-31", 1, 10);

        assertNotNull(result);
        assertNotNull(result.get("data"));
        assertNotNull(result.get("totalCount"));
        assertEquals(0, result.get("totalCount"));
    }

    @Test
    void testQueryMonitorPage_InvalidParameters() {
        // 测试监控列表查询 - 无效参数
        assertThrows(IllegalArgumentException.class, () -> 
                applicationService.queryMonitorPage("cat-001", "test", "SN001", "1", 
                        "2026-01-01", "2026-12-31", 0, 10));

        assertThrows(IllegalArgumentException.class, () -> 
                applicationService.queryMonitorPage("cat-001", "test", "SN001", "1", 
                        "2026-01-01", "2026-12-31", 1, 0));
    }

    @Test
    void testGetSelectorDataInstList_EmptyResult() {
        // 测试选择器数据查询 - 空结果
        ProcessInstanceSelectorDTO dto = new ProcessInstanceSelectorDTO();
        dto.setPageNum(1);
        dto.setPageSize(10);

        var result = applicationService.getSelectorDataInstList(dto);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void testGetTimeline_EmptyInstId() {
        // 测试获取时间线 - 空实例ID
        var result = applicationService.getTimeline("");

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void testGetTrace_EmptyInstId() {
        // 测试获取进度图 - 空实例ID
        String result = applicationService.getTrace("");

        assertNotNull(result);
        assertEquals("", result);
    }

    @Test
    void testGetProfile_EmptyParameters() {
        // 测试获取流程概况 - 空参数
        Map<String, Object> result = applicationService.getProfile("", "", "", "");

        assertNotNull(result);
        assertNotNull(result.get("procId"));
        assertNotNull(result.get("instId"));
        assertNotNull(result.get("variables"));
    }

    /**
     * 20261016-chenweihua：行为随产品第 5 条「取不到就报错」调整。
     *
     * <p>原断言是「空参数返回一个带默认按钮的 VO」——那正是本次要删掉的静默回退：
     * 缺实例 ID 时返回一套看起来正常、实则与任何配置无关的数据。
     * 现在缺实例 ID 直接抛 {@code INSTANCE_NOT_FOUND}，由统一异常处理转 404。
     */
    @Test
    void testGetProfileDetail_EmptyParameters() {
        // 测试获取流程详情 - 空参数应报错，而不是返回空壳 VO
        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> applicationService.getProfileDetail("", "", "", "", ""));
        assertEquals("INSTANCE_NOT_FOUND", ex.getErrorCode());
    }

    @Test
    void testSaveFormData_EmptyData() {
        // 测试保存表单数据 - 空数据
        Map<String, Object> formData = new HashMap<>();
        
        applicationService.saveFormData("test-inst-001", formData);

        // 验证方法执行不抛异常
        // 实际保存逻辑由 Flowable 引擎处理
    }

    @Test
    void testSaveDraftCallback_EmptyData() {
        // 测试保存草稿 - 空数据
        SaveDraftCallbackDTO dto = new SaveDraftCallbackDTO();
        dto.setUserId("user-001");
        dto.setUserName("测试用户");
        dto.setProcKey("test-process");
        dto.setDraftData("");

        var result = applicationService.saveDraftCallback(dto);

        assertNotNull(result);
        assertNotNull(result.getInstId());
    }

    @Test
    void testGetDraftData_EmptyInstId() {
        // 测试获取草稿数据 - 空实例ID
        Map<String, Object> result = applicationService.getDraftData("");

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void testServiceDependencies_NotNull() {
        // 测试服务依赖注入
        assertNotNull(applicationService);
        // 验证 Facade 模式下各个服务都已正确注入
    }

    @Test
    void testFacadeMethods_AllExist() {
        // 测试 Facade 方法存在性
        // 验证核心公共方法仍然存在
        assertNotNull(applicationService);
        assertNotNull(applicationService.getClass());
        // 测试部分核心方法
        try {
            applicationService.getClass().getMethod("queryPage", ProcessInstanceQueryDTO.class);
        } catch (NoSuchMethodException e) {
            fail("queryPage method not found");
        }
    }
}

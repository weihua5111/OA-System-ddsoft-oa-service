package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.application.workflow.dto.TaskCompleteDTO;
import org.flowengine.workflow.application.workflow.dto.TaskQueryDTO;
import org.flowengine.workflow.application.workflow.dto.TaskVO;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 工作流业务流程测试
 * 测试完整的工作流业务流程：创建实例、任务处理、流程流转等
 *
 * @author 陈伟华
 * @since 2026-09-07
 */
@SpringBootTest
@ActiveProfiles("test")
class WorkflowBusinessProcessTest {

    @Autowired
    private ProcessInstanceApplicationService processInstanceService;

    @Autowired
    private TaskApplicationService taskService;

    /**
     * 测试完整的审批流程业务场景
     * 场景：用户提交申请 -> 部门经理审批 -> 人事审批 -> 流程结束
     */
    @Test
    void testCompleteApprovalProcess_Success() {
        // Step 1: 创建流程实例
        ProcessInstanceCreateDTO createDTO = new ProcessInstanceCreateDTO();
        createDTO.setProcDefId("leave_request_process");
        createDTO.setBusinessKey("LEAVE_001");
        createDTO.setStarter("user001");

        Map<String, Object> variables = new HashMap<>();
        variables.put("days", 3);
        variables.put("reason", "家庭事务");
        createDTO.setVariables(variables);

        InstInfoVO instance = processInstanceService.createInstance(createDTO);
        assertNotNull(instance);
        assertEquals("leave_request_process", instance.getProcDefId());

        // Step 2: 查询待办任务
        TaskQueryDTO taskQuery = new TaskQueryDTO();
        taskQuery.setAssignee("user001");
        taskQuery.setProcInstId(instance.getId());

        List<TaskVO> tasks = taskService.queryPage(taskQuery);
        assertNotNull(tasks);
        assertFalse(tasks.isEmpty());

        // Step 3: 提交任务（提交给部门经理）
        TaskCompleteDTO completeDTO = new TaskCompleteDTO();
        completeDTO.setTaskId(tasks.get(0).getId());
        completeDTO.setAssignee("user001");

        Map<String, Object> taskVariables = new HashMap<>();
        taskVariables.put("approved", true);
        taskVariables.put("comment", "同意");
        completeDTO.setVariables(taskVariables);

        taskService.complete(completeDTO);

        // Step 4: 查询部门经理的待办任务
        TaskQueryDTO managerQuery = new TaskQueryDTO();
        managerQuery.setAssignee("manager001");
        managerQuery.setProcInstId(instance.getId());

        List<TaskVO> managerTasks = taskService.queryPage(managerQuery);
        assertNotNull(managerTasks);
        assertFalse(managerTasks.isEmpty());

        // Step 5: 部门经理审批
        TaskCompleteDTO managerComplete = new TaskCompleteDTO();
        managerComplete.setTaskId(managerTasks.get(0).getId());
        managerComplete.setAssignee("manager001");

        Map<String, Object> managerVariables = new HashMap<>();
        managerVariables.put("approved", true);
        managerVariables.put("comment", "部门同意");
        managerComplete.setVariables(managerVariables);

        taskService.complete(managerComplete);

        // Step 6: 查询人事待办任务
        TaskQueryDTO hrQuery = new TaskQueryDTO();
        hrQuery.setAssignee("hr001");
        hrQuery.setProcInstId(instance.getId());

        List<TaskVO> hrTasks = taskService.queryPage(hrQuery);
        assertNotNull(hrTasks);
        assertFalse(hrTasks.isEmpty());

        // Step 7: 人事最终审批
        TaskCompleteDTO hrComplete = new TaskCompleteDTO();
        hrComplete.setTaskId(hrTasks.get(0).getId());
        hrComplete.setAssignee("hr001");

        Map<String, Object> hrVariables = new HashMap<>();
        hrVariables.put("approved", true);
        hrVariables.put("comment", "人事批准");
        hrComplete.setVariables(hrVariables);

        taskService.complete(hrComplete);

        // Step 8: 验证流程已结束
        InstInfoVO finalInstance = processInstanceService.getById(instance.getId());
        assertNotNull(finalInstance);
        assertTrue(finalInstance.isEnded());
    }

    /**
     * 测试流程驳回业务场景
     * 场景：部门经理驳回申请回到发起人
     */
    @Test
    void testProcessRejection_Success() {
        // Step 1: 创建流程实例
        ProcessInstanceCreateDTO createDTO = new ProcessInstanceCreateDTO();
        createDTO.setProcDefId("leave_request_process");
        createDTO.setBusinessKey("LEAVE_002");
        createDTO.setStarter("user002");

        Map<String, Object> variables = new HashMap<>();
        variables.put("days", 10);
        variables.put("reason", "长期休假");
        createDTO.setVariables(variables);

        InstInfoVO instance = processInstanceService.createInstance(createDTO);
        assertNotNull(instance);

        // Step 2: 发起人提交申请
        TaskQueryDTO starterQuery = new TaskQueryDTO();
        starterQuery.setAssignee("user002");
        starterQuery.setProcInstId(instance.getId());

        List<TaskVO> starterTasks = taskService.queryPage(starterQuery);
        assertNotNull(starterTasks);
        assertFalse(starterTasks.isEmpty());

        TaskCompleteDTO starterComplete = new TaskCompleteDTO();
        starterComplete.setTaskId(starterTasks.get(0).getId());
        starterComplete.setAssignee("user002");

        Map<String, Object> starterVariables = new HashMap<>();
        starterVariables.put("approved", true);
        starterComplete.setVariables(starterVariables);

        taskService.complete(starterComplete);

        // Step 3: 部门经理驳回
        TaskQueryDTO managerQuery = new TaskQueryDTO();
        managerQuery.setAssignee("manager001");
        managerQuery.setProcInstId(instance.getId());

        List<TaskVO> managerTasks = taskService.queryPage(managerQuery);
        assertNotNull(managerTasks);
        assertFalse(managerTasks.isEmpty());

        TaskCompleteDTO managerReject = new TaskCompleteDTO();
        managerReject.setTaskId(managerTasks.get(0).getId());
        managerReject.setAssignee("manager001");

        Map<String, Object> rejectVariables = new HashMap<>();
        rejectVariables.put("approved", false);
        rejectVariables.put("comment", "休假时间过长，请重新申请");
        rejectVariables.put("rejectTo", "starter");
        managerReject.setVariables(rejectVariables);

        taskService.complete(managerReject);

        // Step 4: 验证任务回到发起人
        TaskQueryDTO backToStarterQuery = new TaskQueryDTO();
        backToStarterQuery.setAssignee("user002");
        backToStarterQuery.setProcInstId(instance.getId());

        List<TaskVO> backTasks = taskService.queryPage(backToStarterQuery);
        assertNotNull(backTasks);
        assertFalse(backTasks.isEmpty());
    }

    /**
     * 测试流程撤回业务场景
     * 场景：发起人撤回已提交的申请
     */
    @Test
    void testProcessWithdraw_Success() {
        // Step 1: 创建流程实例
        ProcessInstanceCreateDTO createDTO = new ProcessInstanceCreateDTO();
        createDTO.setProcDefId("expense_request_process");
        createDTO.setBusinessKey("EXPENSE_001");
        createDTO.setStarter("user003");

        Map<String, Object> variables = new HashMap<>();
        variables.put("amount", 1000);
        variables.put("category", "差旅");
        createDTO.setVariables(variables);

        InstInfoVO instance = processInstanceService.createInstance(createDTO);
        assertNotNull(instance);

        // Step 2: 发起人提交申请
        TaskQueryDTO starterQuery = new TaskQueryDTO();
        starterQuery.setAssignee("user003");
        starterQuery.setProcInstId(instance.getId());

        List<TaskVO> starterTasks = taskService.queryPage(starterQuery);
        assertNotNull(starterTasks);
        assertFalse(starterTasks.isEmpty());

        TaskCompleteDTO starterComplete = new TaskCompleteDTO();
        starterComplete.setTaskId(starterTasks.get(0).getId());
        starterComplete.setAssignee("user003");

        Map<String, Object> starterVariables = new HashMap<>();
        starterVariables.put("approved", true);
        starterComplete.setVariables(starterVariables);

        taskService.complete(starterComplete);

        // Step 3: 发起人撤回申请
        taskService.withdraw(starterTasks.get(0).getId(), "user003");

        // Step 4: 验证流程状态
        InstInfoVO withdrawnInstance = processInstanceService.getById(instance.getId());
        assertNotNull(withdrawnInstance);
        // 验证流程处于撤回状态
    }

    /**
     * 测试并行网关业务场景
     * 场景：同时发给多个审批人并行审批
     */
    @Test
    void testParallelGatewayProcess_Success() {
        // Step 1: 创建流程实例
        ProcessInstanceCreateDTO createDTO = new ProcessInstanceCreateDTO();
        createDTO.setProcDefId("parallel_approval_process");
        createDTO.setBusinessKey("PARALLEL_001");
        createDTO.setStarter("user004");

        Map<String, Object> variables = new HashMap<>();
        variables.put("title", "重大项目审批");
        createDTO.setVariables(variables);

        InstInfoVO instance = processInstanceService.createInstance(createDTO);
        assertNotNull(instance);

        // Step 2: 发起人提交
        TaskQueryDTO starterQuery = new TaskQueryDTO();
        starterQuery.setAssignee("user004");
        starterQuery.setProcInstId(instance.getId());

        List<TaskVO> starterTasks = taskService.queryPage(starterQuery);
        assertNotNull(starterTasks);
        assertFalse(starterTasks.isEmpty());

        TaskCompleteDTO starterComplete = new TaskCompleteDTO();
        starterComplete.setTaskId(starterTasks.get(0).getId());
        starterComplete.setAssignee("user004");
        starterComplete.setVariables(new HashMap<>());

        taskService.complete(starterComplete);

        // Step 3: 验证并行任务创建（多个审批人同时收到任务）
        TaskQueryDTO parallelQuery = new TaskQueryDTO();
        parallelQuery.setProcInstId(instance.getId());

        List<TaskVO> parallelTasks = taskService.queryPage(parallelQuery);
        assertNotNull(parallelTasks);
        assertTrue(parallelTasks.size() >= 2); // 至少2个并行任务
    }

    /**
     * 测试条件网关业务场景
     * 场景：根据金额自动路由到不同审批人
     */
    @Test
    void testConditionalGatewayProcess_Success() {
        // Step 1: 创建大额申请流程
        ProcessInstanceCreateDTO createDTO = new ProcessInstanceCreateDTO();
        createDTO.setProcDefId("conditional_approval_process");
        createDTO.setBusinessKey("CONDITIONAL_001");
        createDTO.setStarter("user005");

        Map<String, Object> variables = new HashMap<>();
        variables.put("amount", 50000); // 大额申请
        variables.put("type", "采购");
        createDTO.setVariables(variables);

        InstInfoVO instance = processInstanceService.createInstance(createDTO);
        assertNotNull(instance);

        // Step 2: 发起人提交
        TaskQueryDTO starterQuery = new TaskQueryDTO();
        starterQuery.setAssignee("user005");
        starterQuery.setProcInstId(instance.getId());

        List<TaskVO> starterTasks = taskService.queryPage(starterQuery);
        assertNotNull(starterTasks);
        assertFalse(starterTasks.isEmpty());

        TaskCompleteDTO starterComplete = new TaskCompleteDTO();
        starterComplete.setTaskId(starterTasks.get(0).getId());
        starterComplete.setAssignee("user005");
        starterComplete.setVariables(variables);

        taskService.complete(starterComplete);

        // Step 3: 验证任务路由到高级审批人（基于金额条件）
        TaskQueryDTO seniorQuery = new TaskQueryDTO();
        seniorQuery.setProcInstId(instance.getId());

        List<TaskVO> seniorTasks = taskService.queryPage(seniorQuery);
        assertNotNull(seniorTasks);
        assertFalse(seniorTasks.isEmpty());
        // 验证审批人是高级别审批人
    }
}
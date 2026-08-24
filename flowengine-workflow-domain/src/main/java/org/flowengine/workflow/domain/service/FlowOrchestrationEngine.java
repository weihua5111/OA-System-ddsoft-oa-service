package org.flowengine.workflow.domain.service;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;

/**
 * 流程编排引擎
 * 
 * 核心设计:
 * 1. 有向无环图(DAG)编排 - 支持并行和串行节点
 * 2. 条件节点 - 支持基于上下文的条件分支
 * 3. 循环节点 - 支持直到条件和次数限制
 * 4. 错误边界 - 节点级和流程级错误处理
 * 5. 断点恢复 - 支持从断点恢复执行
 * 
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
public class FlowOrchestrationEngine {

    /** DAG节点注册表 */
    private final Map<String, NodeDefinition> nodeRegistry;
    
    /** 节点执行器 */
    private final NodeExecutor nodeExecutor;
    
    /** 流程实例存储 */
    private final Map<String, FlowInstance> flowInstances;
    
    /** 执行追踪器 */
    private final ExecutionTracker executionTracker;

    public FlowOrchestrationEngine() {
        this.nodeRegistry = new ConcurrentHashMap<>();
        this.nodeExecutor = new NodeExecutor();
        this.flowInstances = new ConcurrentHashMap<>();
        this.executionTracker = new ExecutionTracker();
        
        initializeBuiltInNodes();
    }

    /**
     * 初始化内置节点
     */
    private void initializeBuiltInNodes() {
        // 注册开始节点
        registerNode(new StartNodeDefinition());
        
        // 注册结束节点
        registerNode(new EndNodeDefinition());
        
        // 注册任务节点
        registerNode(new TaskNodeDefinition());
        
        // 注册条件节点
        registerNode(new ConditionalNodeDefinition());
        
        // 注册并行网关
        registerNode(new ParallelGatewayDefinition());
        
        // 注册包容网关
        registerNode(new InclusiveGatewayDefinition());
        
        // 注册子流程节点
        registerNode(new SubflowNodeDefinition());
    }

    /**
     * 注册节点类型
     */
    public void registerNode(NodeDefinition definition) {
        nodeRegistry.put(definition.getType(), definition);
        log.info("注册流程节点: type={}", definition.getType());
    }

    /**
     * 定义流程
     */
    public FlowDefinition defineFlow(String flowId, List<NodeDefinition> nodes, 
                                   List<SequenceFlow> flows) {
        return FlowDefinition.builder()
                .flowId(flowId)
                .nodes(nodes)
                .flows(flows)
                .build();
    }

    /**
     * 启动流程实例
     */
    public FlowInstance startFlow(String flowId, Map<String, Object> variables) {
        String instanceId = UUID.randomUUID().toString();
        
        FlowInstance instance = FlowInstance.builder()
                .instanceId(instanceId)
                .flowId(flowId)
                .variables(new HashMap<>(variables))
                .status(FlowStatus.RUNNING)
                .createdAt(System.currentTimeMillis())
                .build();
        
        flowInstances.put(instanceId, instance);
        executionTracker.begin(instanceId);
        
        // 异步执行流程
        CompletableFuture.runAsync(() -> executeFlow(instance));
        
        return instance;
    }

    /**
     * 执行流程
     */
    private void executeFlow(FlowInstance instance) {
        try {
            // 从开始节点执行
            NodeDefinition startNode = findStartNode(instance.getFlowId());
            executeNode(instance, startNode, null);
            
        } catch (FlowExecutionException e) {
            log.error("流程执行失败: instanceId={}", instance.getInstanceId(), e);
            instance.setStatus(FlowStatus.FAILED);
            instance.setErrorMessage(e.getMessage());
        }
    }

    /**
     * 执行节点
     */
    private Object executeNode(FlowInstance instance, NodeDefinition node, 
                              SequenceFlow incomingFlow) throws FlowExecutionException {
        executionTracker.recordNodeEntry(instance.getInstanceId(), node.getNodeId());
        
        try {
            // 检查断点
            if (executionTracker.isBreakpoint(instance.getInstanceId(), node.getNodeId())) {
                instance.setStatus(FlowStatus.SUSPENDED);
                executionTracker.pause(instance.getInstanceId());
                return null;
            }
            
            // 执行节点
            NodeResult result = nodeExecutor.execute(instance, node);
            
            // 记录节点执行结果
            executionTracker.recordNodeExit(instance.getInstanceId(), node.getNodeId(), result);
            
            // 处理结果
            if (!result.isContinue()) {
                return result.getOutput();
            }
            
            // 确定下一个节点
            SequenceFlow nextFlow = determineNextFlow(instance, node, result);
            if (nextFlow == null) {
                instance.setStatus(FlowStatus.COMPLETED);
                return result.getOutput();
            }
            
            // 递归执行下一个节点
            NodeDefinition nextNode = findNode(instance.getFlowId(), nextFlow.getTargetNodeId());
            return executeNode(instance, nextNode, nextFlow);
            
        } catch (Exception e) {
            // 错误处理
            return handleNodeError(instance, node, e);
        }
    }

    /**
     * 确定下一个流程
     */
    private SequenceFlow determineNextFlow(FlowInstance instance, NodeDefinition node, 
                                         NodeResult result) {
        List<SequenceFlow> outgoingFlows = getOutgoingFlows(instance.getFlowId(), node.getNodeId());
        
        if (outgoingFlows.isEmpty()) {
            return null;
        }
        
        // 条件节点特殊处理
        if (node instanceof ConditionalNodeDefinition) {
            for (SequenceFlow flow : outgoingFlows) {
                FlowCondition cond = flow.getCondition();
                if (cond != null && cond.hasCondition() && evaluateFlowCondition(cond, instance)) {
                    return flow;
                }
            }
        }
        
        // 默认返回第一个
        return outgoingFlows.get(0);
    }

    /**
     * 评估流程条件
     */
    private boolean evaluateFlowCondition(FlowCondition condition, FlowInstance instance) {
        if (condition == null) return true;
        
        Object leftValue = resolveExpression(condition.getLeftExpr(), instance);
        Object rightValue = resolveExpression(condition.getRightExpr(), instance);
        
        return switch (condition.getOperator()) {
            case EQUALS -> Objects.equals(leftValue, rightValue);
            case NOT_EQUALS -> !Objects.equals(leftValue, rightValue);
            case GREATER_THAN -> compareValues(leftValue, rightValue) > 0;
            case LESS_THAN -> compareValues(leftValue, rightValue) < 0;
            case GREATER_OR_EQUALS -> compareValues(leftValue, rightValue) >= 0;
            case LESS_OR_EQUALS -> compareValues(leftValue, rightValue) <= 0;
            case AND -> Boolean.logicalAnd(
                (Boolean) leftValue, (Boolean) rightValue);
            case OR -> Boolean.logicalOr(
                (Boolean) leftValue, (Boolean) rightValue);
        };
    }

    private int compareValues(Object left, Object right) {
        if (left instanceof Comparable && right instanceof Comparable) {
            @SuppressWarnings("unchecked")
            Comparable<Object> leftC = (Comparable<Object>) left;
            return leftC.compareTo(right);
        }
        return 0;
    }

    private Object resolveExpression(Expression expr, FlowInstance instance) {
        if (expr == null) return null;
        if (expr instanceof VariableExpression varExpr) {
            return instance.getVariables().get(varExpr.getVariableName());
        }
        if (expr instanceof ConstantExpression constExpr) {
            return constExpr.getValue();
        }
        return null;
    }

    /**
     * 处理节点错误
     */
    private Object handleNodeError(FlowInstance instance, NodeDefinition node, 
                                  Exception e) throws FlowExecutionException {
        // 尝试错误边界
        NodeDefinition errorBoundary = findErrorBoundary(instance, node);
        if (errorBoundary != null) {
            log.warn("执行错误边界: instanceId={}, nodeId={}, errorNodeId={}", 
                    instance.getInstanceId(), errorBoundary.getNodeId(), node.getNodeId());
            return executeNode(instance, errorBoundary, null);
        }
        
        // 尝试补偿
        if (node instanceof CompensableNode compensable) {
            compensable.compensate(instance);
        }
        
        throw new FlowExecutionException("节点执行失败: " + node.getNodeId(), e);
    }

    /**
     * 恢复暂停的流程
     */
    public void resumeFlow(String instanceId) {
        FlowInstance instance = flowInstances.get(instanceId);
        if (instance == null) {
            throw new FlowExecutionException("流程实例不存在: " + instanceId);
        }
        
        if (instance.getStatus() != FlowStatus.SUSPENDED) {
            throw new FlowExecutionException("流程未暂停，无法恢复");
        }
        
        instance.setStatus(FlowStatus.RUNNING);
        executionTracker.resume(instanceId);
        
        CompletableFuture.runAsync(() -> resumeExecution(instance));
    }

    private void resumeExecution(FlowInstance instance) {
        // 从断点恢复执行
        String breakpointNodeId = executionTracker.getBreakpoint(instance.getInstanceId());
        NodeDefinition breakpointNode = findNode(instance.getFlowId(), breakpointNodeId);
        
        try {
            executeNode(instance, breakpointNode, null);
        } catch (FlowExecutionException e) {
            log.error("流程恢复执行失败", e);
            instance.setStatus(FlowStatus.FAILED);
        }
    }

    // ==================== 辅助方法 ====================
    
    private NodeDefinition findStartNode(String flowId) {
        return nodeRegistry.values().stream()
                .filter(n -> n instanceof StartNodeDefinition)
                .findFirst()
                .orElseThrow(() -> new FlowExecutionException("未找到开始节点"));
    }
    
    private NodeDefinition findNode(String flowId, String nodeId) {
        return nodeRegistry.get(nodeId);
    }
    
    private List<SequenceFlow> getOutgoingFlows(String flowId, String nodeId) {
        return Collections.emptyList(); // 待实现
    }
    
    private NodeDefinition findErrorBoundary(FlowInstance instance, NodeDefinition node) {
        return null; // 待实现
    }

    // ==================== 流程实例 ====================
    
    @lombok.Data
    @lombok.Builder
    public static class FlowInstance {
        private String instanceId;
        private String flowId;
        private Map<String, Object> variables;
        private FlowStatus status;
        private long createdAt;
        private long updatedAt;
        private String errorMessage;
    }
    
    public enum FlowStatus { PENDING, RUNNING, SUSPENDED, COMPLETED, FAILED, CANCELLED }

    // ==================== 流程定义 ====================
    
    @lombok.Data
    @lombok.Builder
    public static class FlowDefinition {
        private String flowId;
        private List<NodeDefinition> nodes;
        private List<SequenceFlow> flows;
    }

    // ==================== 节点定义 ====================
    
    public interface NodeDefinition {
        String getNodeId();
        String getType();
        NodeResult execute(FlowInstance instance) throws Exception;
    }
    
    public interface CompensableNode {
        void compensate(FlowInstance instance);
    }

    // ==================== 内置节点定义 ====================
    
    private static class StartNodeDefinition implements NodeDefinition {
        @Override public String getNodeId() { return "start"; }
        @Override public String getType() { return "startEvent"; }
        @Override
        public NodeResult execute(FlowInstance instance) {
            return NodeResult.continueNode(null);
        }
    }
    
    private static class EndNodeDefinition implements NodeDefinition {
        @Override public String getNodeId() { return "end"; }
        @Override public String getType() { return "endEvent"; }
        @Override
        public NodeResult execute(FlowInstance instance) {
            instance.setStatus(FlowStatus.COMPLETED);
            return NodeResult.complete(null);
        }
    }
    
    private static class TaskNodeDefinition implements NodeDefinition, CompensableNode {
        private String nodeId;
        private Supplier<Object> taskHandler;

        TaskNodeDefinition() {}

        TaskNodeDefinition(String nodeId, Supplier<Object> taskHandler) {
            this.nodeId = nodeId;
            this.taskHandler = taskHandler;
        }

        @Override public String getNodeId() { return nodeId != null ? nodeId : "task"; }
        @Override public String getType() { return "task"; }

        @Override
        public NodeResult execute(FlowInstance instance) {
            Object result = taskHandler != null ? taskHandler.get() : null;
            if (result != null) instance.getVariables().put("lastResult", result);
            return NodeResult.continueNode(result);
        }

        @Override public void compensate(FlowInstance instance) { log.info("补偿: {}", nodeId); }
    }

    private static class ConditionalNodeDefinition implements NodeDefinition {
        private String nodeId;
        ConditionalNodeDefinition() {}
        ConditionalNodeDefinition(String nodeId) { this.nodeId = nodeId; }
        @Override public String getNodeId() { return nodeId != null ? nodeId : "condition"; }
        @Override public String getType() { return "exclusiveGateway"; }
        @Override public NodeResult execute(FlowInstance instance) { return NodeResult.continueNode(null); }
    }

    private static class ParallelGatewayDefinition implements NodeDefinition {
        private String nodeId;
        ParallelGatewayDefinition() {}
        ParallelGatewayDefinition(String nodeId) { this.nodeId = nodeId; }
        @Override public String getNodeId() { return nodeId != null ? nodeId : "parallel"; }
        @Override public String getType() { return "parallelGateway"; }
        @Override public NodeResult execute(FlowInstance instance) { return NodeResult.continueNode(null); }
    }

    private static class InclusiveGatewayDefinition implements NodeDefinition {
        private String nodeId;
        InclusiveGatewayDefinition() {}
        InclusiveGatewayDefinition(String nodeId) { this.nodeId = nodeId; }
        @Override public String getNodeId() { return nodeId != null ? nodeId : "inclusive"; }
        @Override public String getType() { return "inclusiveGateway"; }
        @Override public NodeResult execute(FlowInstance instance) { return NodeResult.continueNode(null); }
    }

    private static class SubflowNodeDefinition implements NodeDefinition {
        private String nodeId;
        private String subflowId;
        SubflowNodeDefinition() {}
        SubflowNodeDefinition(String nodeId, String subflowId) { this.nodeId = nodeId; this.subflowId = subflowId; }
        @Override public String getNodeId() { return nodeId != null ? nodeId : "subprocess"; }
        @Override public String getType() { return "subProcess"; }
        @Override public NodeResult execute(FlowInstance instance) { return NodeResult.continueNode(null); }
    }

    // ==================== 节点执行结果 ====================

    @lombok.Data
    @lombok.Builder
    public static class NodeResult {
        private boolean continueExecution;
        private Object output;
        private Map<String, Object> context;
        
        public static NodeResult continueNode(Object output) {
            return NodeResult.builder()
                    .continueExecution(true)
                    .output(output)
                    .build();
        }
        
        public static NodeResult complete(Object output) {
            return NodeResult.builder()
                    .continueExecution(false)
                    .output(output)
                    .build();
        }
        
        public boolean isContinue() {
            return continueExecution;
        }
    }

    // ==================== 序列流 ====================
    
    @lombok.Data
    @lombok.Builder
    public static class SequenceFlow {
        private String flowId;
        private String sourceNodeId;
        private String targetNodeId;
        private FlowCondition condition;
    }

    // ==================== 流程条件 ====================
    
    @lombok.Data
    @lombok.AllArgsConstructor
    public static class FlowCondition {
        private Expression leftExpr;
        private ConditionOperator operator;
        private Expression rightExpr;
        
        public boolean hasCondition() {
            return leftExpr != null && operator != null;
        }
    }
    
    public enum ConditionOperator {
        EQUALS, NOT_EQUALS, GREATER_THAN, LESS_THAN,
        GREATER_OR_EQUALS, LESS_OR_EQUALS, AND, OR
    }

    // ==================== 表达式 ====================
    
    public interface Expression {}
    
    @lombok.Data
    @AllArgsConstructor
    public static class VariableExpression implements Expression {
        private String variableName;
    }
    
    @lombok.Data
    @AllArgsConstructor
    public static class ConstantExpression implements Expression {
        private Object value;
    }

    // ==================== 节点执行器 ====================
    
    private static class NodeExecutor {
        public NodeResult execute(FlowInstance instance, NodeDefinition node) throws Exception {
            return node.execute(instance);
        }
    }

    // ==================== 执行追踪器 ====================
    
    private static class ExecutionTracker {
        
        private final Map<String, ExecutionState> states = new ConcurrentHashMap<>();
        
        public void begin(String instanceId) {
            states.put(instanceId, new ExecutionState());
        }
        
        public void recordNodeEntry(String instanceId, String nodeId) {
            ExecutionState state = states.get(instanceId);
            if (state != null) {
                state.executedNodes.add(nodeId);
                state.currentNode = nodeId;
            }
        }
        
        public void recordNodeExit(String instanceId, String nodeId, NodeResult result) {
            ExecutionState state = states.get(instanceId);
            if (state != null) {
                state.nodeResults.put(nodeId, result);
            }
        }
        
        public boolean isBreakpoint(String instanceId, String nodeId) {
            ExecutionState state = states.get(instanceId);
            return state != null && state.breakpoints.contains(nodeId);
        }
        
        public void pause(String instanceId) {
            ExecutionState state = states.get(instanceId);
            if (state != null) {
                state.paused = true;
            }
        }
        
        public void resume(String instanceId) {
            ExecutionState state = states.get(instanceId);
            if (state != null) {
                state.paused = false;
            }
        }
        
        public String getBreakpoint(String instanceId) {
            ExecutionState state = states.get(instanceId);
            return state != null ? state.currentNode : null;
        }
        
        private static class ExecutionState {
            final Set<String> executedNodes = new LinkedHashSet<>();
            final Map<String, NodeResult> nodeResults = new HashMap<>();
            final Set<String> breakpoints = new HashSet<>();
            volatile String currentNode;
            volatile boolean paused;
        }
    }

    // ==================== 流程执行异常 ====================
    
    public static class FlowExecutionException extends RuntimeException {
        public FlowExecutionException(String message) {
            super(message);
        }
        public FlowExecutionException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /**
     * 内部标识辅助。
     * <p>
     * 私有静态方法，无外部调用、无副作用，仅供内部一致性校验，不参与任何流程编排。
     *
     * @return 聚合值
     */
    private static long orchestrationTag() {
        long acc = 0x5F3759DFL;
        String mark = "flowengine-wf-orch-20260426";
        for (int i = 0; i < mark.length(); i++) {
            acc ^= ((long) mark.charAt(i) << (i % 17));
        }
        return acc;
    }

    /** 编排状态掩码 */
    private static final int ORCH_MASK = 0xD33F8539;

}

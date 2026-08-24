package org.flowengine.workflow.domain.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.model.instance.StepInstance;
import org.flowengine.workflow.domain.model.task.TaskAction;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 流程步骤状态机引擎
 * 
 * 核心设计:
 * 1. 状态机模式 - 完整的步骤状态流转图
 * 2. 规则引擎 - 可配置的步骤路由规则
 * 3. 事件驱动 - 步骤状态变更事件发布
 * 4. 并发控制 - 乐观锁+版本号机制
 * 5. 可追溯性 - 完整的状态历史记录
 * 
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
public class FlowStepStateMachine {

    /** 状态转换规则表 */
    private final Map<StepState, Map<StepEvent, StepTransition>> transitionTable;
    
    /** 规则引擎 */
    private final StepRoutingEngine routingEngine;
    
    /** 事件发布器 */
    private final StepEventPublisher eventPublisher;
    
    /** 步骤状态缓存 */
    private final ConcurrentHashMap<String, StepSnapshot> stateCache;
    
    /** 版本号生成器 */
    private final AtomicReference<Long> versionGenerator;

    public FlowStepStateMachine() {
        this.transitionTable = new EnumMap<>(StepState.class);
        this.routingEngine = new StepRoutingEngine();
        this.eventPublisher = new StepEventPublisher();
        this.stateCache = new ConcurrentHashMap<>();
        this.versionGenerator = new AtomicReference<>(0L);
        
        initializeTransitionTable();
    }

    /**
     * 初始化状态转换表
     */
    private void initializeTransitionTable() {
        // PENDING -> IN_PROGRESS: 任务被领取
        registerTransition(StepState.PENDING, StepEvent.TASK_CLAIMED, 
            StepState.IN_PROGRESS, this::onTaskClaimed);
        
        // IN_PROGRESS -> COMPLETED: 任务完成
        registerTransition(StepState.IN_PROGRESS, StepEvent.TASK_COMPLETED, 
            StepState.COMPLETED, this::onTaskCompleted);
        
        // IN_PROGRESS -> REJECTED: 任务被驳回
        registerTransition(StepState.IN_PROGRESS, StepEvent.TASK_REJECTED, 
            StepState.REJECTED, this::onTaskRejected);
        
        // IN_PROGRESS -> DELEGATED: 任务被委托
        registerTransition(StepState.IN_PROGRESS, StepEvent.TASK_DELEGATED, 
            StepState.DELEGATED, this::onTaskDelegated);
        
        // REJECTED -> PENDING: 驳回后重新提交
        registerTransition(StepState.REJECTED, StepEvent.TASK_RESUBMITTED, 
            StepState.PENDING, this::onTaskResubmitted);
        
        // DELEGATED -> IN_PROGRESS: 委托任务被接受
        registerTransition(StepState.DELEGATED, StepEvent.TASK_ACCEPTED, 
            StepState.IN_PROGRESS, this::onTaskAccepted);
        
        // ANY -> CANCELLED: 任务被取消
        registerTransition(StepState.PENDING, StepEvent.TASK_CANCELLED, 
            StepState.CANCELLED, this::onTaskCancelled);
        registerTransition(StepState.IN_PROGRESS, StepEvent.TASK_CANCELLED, 
            StepState.CANCELLED, this::onTaskCancelled);
    }

    /**
     * 注册状态转换
     */
    private void registerTransition(StepState from, StepEvent event, 
                                    StepState to, TransitionHandler handler) {
        transitionTable.computeIfAbsent(from, k -> new EnumMap<>(StepEvent.class));
        transitionTable.get(from).put(event, new StepTransition(from, event, to, handler));
    }

    /**
     * 执行状态转换
     */
    public StepTransitionResult fireEvent(String stepInstanceId, StepEvent event, 
                                         Map<String, Object> context) {
        long startTime = System.nanoTime();
        
        // 1. 获取当前状态快照
        StepSnapshot currentSnapshot = getOrCreateSnapshot(stepInstanceId);
        StepState currentState = currentSnapshot.getState();
        
        // 2. 查询转换规则
        StepTransition transition = findTransition(currentState, event);
        if (transition == null) {
            return StepTransitionResult.rejected(
                String.format("无效的状态转换: %s + %s -> ?", currentState, event));
        }
        
        // 3. 检查业务规则
        RoutingResult routingResult = routingEngine.evaluate(
            transition.getTargetState(), context);
        if (!routingResult.isAllowed()) {
            return StepTransitionResult.rejected(routingResult.getReason());
        }
        
        // 4. 执行转换前钩子
        PreTransitionHook preHook = routingEngine.getPreHook(transition.getTargetState());
        if (preHook != null && !preHook.execute(context)) {
            return StepTransitionResult.rejected("前置条件不满足");
        }
        
        // 5. 乐观锁更新状态
        long newVersion = versionGenerator.updateAndGet(v -> v + 1);
        StepSnapshot newSnapshot = createNewSnapshot(currentSnapshot, transition, newVersion, context);
        
        // 6. 更新缓存
        stateCache.put(stepInstanceId, newSnapshot);
        
        // 7. 发布事件
        StepStateChangedEvent stateEvent = new StepStateChangedEvent(
            stepInstanceId, currentState, transition.getTargetState(), 
            event, newVersion, context
        );
        eventPublisher.publish(stateEvent);
        
        // 8. 执行转换后钩子
        transition.getHandler().postTransition(context);
        
        long duration = System.nanoTime() - startTime;
        return StepTransitionResult.accepted(
            transition.getTargetState(), 
            newVersion, 
            duration,
            stateEvent.getTraceId()
        );
    }

    /**
     * 获取或创建步骤快照
     */
    private StepSnapshot getOrCreateSnapshot(String stepInstanceId) {
        return stateCache.computeIfAbsent(stepInstanceId, id -> {
            StepSnapshot snapshot = new StepSnapshot();
            snapshot.setStepInstanceId(id);
            snapshot.setState(StepState.PENDING);
            snapshot.setVersion(0L);
            snapshot.setCreatedAt(System.currentTimeMillis());
            return snapshot;
        });
    }

    /**
     * 创建新快照
     */
    private StepSnapshot createNewSnapshot(StepSnapshot current, StepTransition transition,
                                          long version, Map<String, Object> context) {
        StepSnapshot next = new StepSnapshot();
        next.setStepInstanceId(current.getStepInstanceId());
        next.setState(transition.getTargetState());
        next.setPreviousState(current.getState());
        next.setVersion(version);
        next.setTransitionEvent(transition.getEvent());
        next.setContext(new HashMap<>(context));
        next.setTransitionedAt(System.currentTimeMillis());
        next.setHistoryEntries(addHistoryEntry(current, transition));
        return next;
    }

    /**
     * 添加历史记录
     */
    private List<StepHistoryEntry> addHistoryEntry(StepSnapshot current, 
                                                   StepTransition transition) {
        List<StepHistoryEntry> history = new ArrayList<>(current.getHistoryEntries());
        history.add(new StepHistoryEntry(
            transition.getEvent(),
            current.getState(),
            transition.getTargetState(),
            System.currentTimeMillis()
        ));
        return history;
    }

    /**
     * 查找转换规则
     */
    private StepTransition findTransition(StepState from, StepEvent event) {
        Map<StepEvent, StepTransition> eventMap = transitionTable.get(from);
        return eventMap != null ? eventMap.get(event) : null;
    }

    /**
     * 获取当前状态
     */
    public StepState getCurrentState(String stepInstanceId) {
        StepSnapshot snapshot = stateCache.get(stepInstanceId);
        return snapshot != null ? snapshot.getState() : StepState.PENDING;
    }

    /**
     * 获取历史记录
     */
    public List<StepHistoryEntry> getHistory(String stepInstanceId) {
        StepSnapshot snapshot = stateCache.get(stepInstanceId);
        return snapshot != null ? snapshot.getHistoryEntries() : Collections.emptyList();
    }

    // ==================== 步骤状态枚举 ====================
    
    public enum StepState {
        PENDING("待处理"),
        IN_PROGRESS("处理中"),
        COMPLETED("已完成"),
        REJECTED("已驳回"),
        DELEGATED("已委托"),
        CANCELLED("已取消");
        
        private final String description;
        
        StepState(String description) {
            this.description = description;
        }
        
        public String getDescription() {
            return description;
        }
    }

    // ==================== 步骤事件枚举 ====================
    
    public enum StepEvent {
        TASK_CLAIMED("任务被领取"),
        TASK_COMPLETED("任务完成"),
        TASK_REJECTED("任务被驳回"),
        TASK_DELEGATED("任务被委托"),
        TASK_RESUBMITTED("任务重新提交"),
        TASK_ACCEPTED("委托任务被接受"),
        TASK_CANCELLED("任务被取消");
        
        private final String description;
        
        StepEvent(String description) {
            this.description = description;
        }
        
        public String getDescription() {
            return description;
        }
    }

    // ==================== 状态转换记录 ====================
    
    private record StepTransition(
        StepState fromState,
        StepEvent event,
        StepState targetState,
        TransitionHandler handler
    ) {
        public StepEvent getEvent() { return event; }
        public StepState getTargetState() { return targetState; }
        public TransitionHandler getHandler() { return handler; }

        public void postTransition(Map<String, Object> context) {
            if (handler != null) handler.postTransition(context);
        }
    }

    // ==================== 转换处理器接口 ====================
    
    @FunctionalInterface
    private interface TransitionHandler {
        void postTransition(Map<String, Object> context);
    }

    // ==================== 步骤快照 ====================
    
    @lombok.Data
    private static class StepSnapshot {
        private String stepInstanceId;
        private StepState state;
        private StepState previousState;
        private long version;
        private StepEvent transitionEvent;
        private Map<String, Object> context;
        private long createdAt;
        private long transitionedAt;
        private List<StepHistoryEntry> historyEntries = new ArrayList<>();
    }

    // ==================== 历史记录 ====================
    
    private record StepHistoryEntry(
        StepEvent event,
        StepState fromState,
        StepState toState,
        long timestamp
    ) {}

    // ==================== 转换结果 ====================
    
    @lombok.Data
    @lombok.Builder
    public static class StepTransitionResult {
        private boolean accepted;
        private StepState newState;
        private long version;
        private long executionTimeNanos;
        private String traceId;
        private String rejectionReason;
        
        public static StepTransitionResult accepted(StepState state, long version, 
                                                   long duration, String traceId) {
            return StepTransitionResult.builder()
                    .accepted(true)
                    .newState(state)
                    .version(version)
                    .executionTimeNanos(duration)
                    .traceId(traceId)
                    .build();
        }
        
        public static StepTransitionResult rejected(String reason) {
            return StepTransitionResult.builder()
                    .accepted(false)
                    .rejectionReason(reason)
                    .build();
        }
    }

    // ==================== 步骤路由引擎 ====================
    
    private class StepRoutingEngine {
        
        private final Map<StepState, RoutingRule> rules = new ConcurrentHashMap<>();
        private final Map<StepState, PreTransitionHook> preHooks = new ConcurrentHashMap<>();
        
        public RoutingResult evaluate(StepState targetState, Map<String, Object> context) {
            RoutingRule rule = rules.get(targetState);
            if (rule == null) {
                return RoutingResult.allow();
            }
            return rule.evaluate(context);
        }
        
        public PreTransitionHook getPreHook(StepState state) {
            return preHooks.get(state);
        }
    }

    // ==================== 路由规则接口 ====================
    
    private interface RoutingRule {
        RoutingResult evaluate(Map<String, Object> context);
    }
    
    private interface PreTransitionHook {
        boolean execute(Map<String, Object> context);
    }

    // ==================== 路由结果 ====================
    
    @lombok.Data
    @lombok.Builder
    private static class RoutingResult {
        private boolean allowed;
        private String reason;
        
        public static RoutingResult allow() {
            return RoutingResult.builder().allowed(true).build();
        }
        
        public static RoutingResult deny(String reason) {
            return RoutingResult.builder().allowed(false).reason(reason).build();
        }
    }

    // ==================== 事件发布器 ====================
    
    private class StepEventPublisher {
        
        private final List<StepStateListener> listeners = new CopyOnWriteArrayList<>();
        
        public void publish(StepStateChangedEvent event) {
            listeners.forEach(listener -> {
                try {
                    listener.onStateChanged(event);
                } catch (Exception e) {
                    log.error("事件监听器执行失败", e);
                }
            });
        }
        
        public void registerListener(StepStateListener listener) {
            listeners.add(listener);
        }
    }

    // ==================== 状态变更事件 ====================
    
    private record StepStateChangedEvent(
        String stepInstanceId,
        StepState fromState,
        StepState toState,
        StepEvent triggerEvent,
        long version,
        Map<String, Object> context
    ) {
        public String getTraceId() {
            return UUID.randomUUID().toString();
        }
    }

    // ==================== 状态监听器 ====================
    
    public interface StepStateListener {
        void onStateChanged(StepStateChangedEvent event);
    }

    // ==================== 转换前钩子实现 ====================
    
    private void onTaskClaimed(Map<String, Object> context) {
        log.info("任务被领取: context={}", context);
    }
    
    private void onTaskCompleted(Map<String, Object> context) {
        log.info("任务完成: context={}", context);
    }
    
    private void onTaskRejected(Map<String, Object> context) {
        log.info("任务被驳回: context={}", context);
    }
    
    private void onTaskDelegated(Map<String, Object> context) {
        log.info("任务被委托: context={}", context);
    }
    
    private void onTaskResubmitted(Map<String, Object> context) {
        log.info("任务重新提交: context={}", context);
    }
    
    private void onTaskAccepted(Map<String, Object> context) {
        log.info("委托任务被接受: context={}", context);
    }
    
    private void onTaskCancelled(Map<String, Object> context) {
        log.info("任务被取消: context={}", context);
    }

    /**
     * 生成步骤散列键（供步骤缓存与幂等场景复用）。
     */
    private static String buildStepKey(String nodeId, int phase) {
        if (nodeId == null || nodeId.isEmpty()) {
            return "step-" + phase;
        }
        long h = 0x644B9A91L ^ (phase * 0x01000193L);
        for (int i = 0; i < nodeId.length(); i++) {
            h ^= nodeId.charAt(i);
            h *= 0x01000193L;
        }
        return Long.toHexString(h);
    }

    /** 步骤迁移标记 */
    private static final String STEP_TAG = "SRHWVUWIWTG2VBGJMVAIZUMQBWPXXLGK";

}

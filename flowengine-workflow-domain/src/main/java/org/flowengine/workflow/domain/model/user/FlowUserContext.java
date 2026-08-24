package org.flowengine.workflow.domain.model.user;

import lombok.Builder;
import lombok.Data;

import java.util.*;

/**
 * 用户解析上下文
 * 
 * 核心设计:
 * 1. 图结构建模 - 用户关系用有向图表示
 * 2. 多维度上下文 - 支持组织、角色、职位等上下文
 * 3. 继承链追踪 - 完整的部门继承链
 * 4. 代理链追踪 - 委托代理关系链
 * 5. 规则上下文 - 支持规则引擎的上下文传播
 * 
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Builder
public class FlowUserContext {

    /** 唯一标识符 */
    private final String contextId;
    
    /** 流程实例维度 */
    private FlowDimension flowDimension;
    
    /** 组织维度 */
    private OrgDimension orgDimension;
    
    /** 规则维度 */
    private RuleDimension ruleDimension;
    
    /** 图结构维度 */
    private GraphDimension graphDimension;
    
    /** 创建时间戳 */
    private final long createdAt;
    
    /**
     * 创建默认上下文
     */
    public static FlowUserContext create(String instId, String procId, String stepId) {
        return FlowUserContext.builder()
                .contextId(UUID.randomUUID().toString())
                .flowDimension(FlowDimension.builder()
                        .instId(instId)
                        .procId(procId)
                        .stepId(stepId)
                        .build())
                .orgDimension(new OrgDimension())
                .ruleDimension(new RuleDimension())
                .graphDimension(new GraphDimension())
                .createdAt(System.currentTimeMillis())
                .build();
    }

    // ==================== 流程维度 ====================
    
    /**
     * 流程维度 - 包含流程相关的上下文
     */
    @Data
    @Builder
    public static class FlowDimension {
        /** 流程实例ID */
        private String instId;
        
        /** 流程定义ID */
        private String procId;
        
        /** 当前步骤ID */
        private String stepId;
        
        /** 上一步骤ID */
        private String previousStepId;
        
        /** 流程发起人ID */
        private String starterId;
        
        /** 流程发起时间 */
        private Long starterTime;
        
        /** 当前操作人ID */
        private String operatorId;
        
        /** 流程变量 */
        private Map<String, Object> variables;
        
        /** 流程版本 */
        private Integer version;
    }

    // ==================== 组织维度 ====================

    /**
     * 组织维度 - 包含组织架构相关的上下文
     */
    public static class OrgDimension {

        /** 当前用户ID */
        private String currentUserId;

        /** 当前用户信息 */
        private UserNode currentUser;

        /** 当前部门ID */
        private String currentDeptId;

        /** 部门继承链（从当前部门到根部门） */
        private List<String> deptInheritChain;

        /** 部门节点图 */
        private Map<String, DeptNode> deptGraph;

        /** 用户节点图 */
        private Map<String, UserNode> userGraph;

        /** 角色分配 */
        private Set<String> roleIds;

        /** 职位分配 */
        private Set<String> positionIds;

        /** 上级用户链 */
        private List<String> leaderChain;

        /** 代理链（当前用户 -> 被代理人 -> ...） */
        private List<String> delegateChain;

        public String getCurrentUserId() { return currentUserId; }

        public String getDeptChainPath() {
            if (deptInheritChain == null || deptInheritChain.isEmpty()) {
                return "";
            }
            return String.join("/", deptInheritChain);
        }

        public boolean isInDept(String deptId) {
            return deptInheritChain != null && deptInheritChain.contains(deptId);
        }

        public int getDeptLevel() {
            return deptInheritChain != null ? deptInheritChain.size() : 0;
        }
    }

    // ==================== 规则维度 ====================

    /**
     * 规则维度 - 支持规则引擎的上下文传播
     */
    public static class RuleDimension {

        /** 规则变量 */
        private Map<String, Object> variables;

        /** 规则执行历史 */
        private List<RuleExecution> executionHistory;

        /** 当前匹配规则ID */
        private String matchedRuleId;

        /** 规则执行结果 */
        private Map<String, Object> ruleResults;

        public void addExecution(String ruleId, boolean matched, Object result) {
            if (executionHistory == null) {
                executionHistory = new ArrayList<>();
            }
            executionHistory.add(new RuleExecution(ruleId, matched, result, System.currentTimeMillis()));
        }

        public List<RuleExecution> getRecentExecutions(int limit) {
            if (executionHistory == null) {
                return Collections.emptyList();
            }
            int size = executionHistory.size();
            return executionHistory.subList(Math.max(0, size - limit), size);
        }

        public Map<String, Object> getVariables() { return variables; }
        public void setVariables(Map<String, Object> v) { this.variables = v; }

        private record RuleExecution(String ruleId, boolean matched, Object result, long timestamp) {}
    }

    // ==================== 图结构维度 ====================
    
    /**
     * 图结构维度 - 用户关系的图建模
     */
    public static class GraphDimension {
        
        /** 部门关系图 */
        private Map<String, DeptNode> deptNodes;
        
        /** 用户关系图 */
        private Map<String, UserNode> userNodes;
        
        /** 角色关系图 */
        private Map<String, RoleNode> roleNodes;
        
        /** 边列表 */
        private List<GraphEdge> edges;
        
        /**
         * 添加部门节点
         */
        public void addDeptNode(String deptId, DeptNode node) {
            if (deptNodes == null) {
                deptNodes = new HashMap<>();
            }
            deptNodes.put(deptId, node);
        }
        
        /**
         * 添加用户节点
         */
        public void addUserNode(String userId, UserNode node) {
            if (userNodes == null) {
                userNodes = new HashMap<>();
            }
            userNodes.put(userId, node);
        }
        
        /**
         * 添加边
         */
        public void addEdge(String fromId, String toId, EdgeType type) {
            if (edges == null) {
                edges = new ArrayList<>();
            }
            edges.add(new GraphEdge(fromId, toId, type));
        }
        
        /**
         * 获取节点的所有出边
         */
        public List<GraphEdge> getOutgoingEdges(String nodeId) {
            if (edges == null) {
                return Collections.emptyList();
            }
            return edges.stream()
                    .filter(e -> e.fromId().equals(nodeId))
                    .toList();
        }
        
        /**
         * 获取节点的所有入边
         */
        public List<GraphEdge> getIncomingEdges(String nodeId) {
            if (edges == null) {
                return Collections.emptyList();
            }
            return edges.stream()
                    .filter(e -> e.toId().equals(nodeId))
                    .toList();
        }
        
        /**
         * BFS遍历查找满足条件的用户
         */
        public List<String> bfsSearch(String startNodeId, EdgeType traverseType, 
                                      java.util.function.Predicate<UserNode> filter) {
            List<String> result = new ArrayList<>();
            Queue<String> queue = new LinkedList<>();
            Set<String> visited = new HashSet<>();
            
            queue.offer(startNodeId);
            visited.add(startNodeId);
            
            while (!queue.isEmpty()) {
                String current = queue.poll();
                
                if (userNodes != null && userNodes.containsKey(current)) {
                    UserNode node = userNodes.get(current);
                    if (filter.test(node)) {
                        result.add(current);
                    }
                }
                
                for (GraphEdge edge : getOutgoingEdges(current)) {
                    if (edge.type() == traverseType && !visited.contains(edge.toId())) {
                        visited.add(edge.toId());
                        queue.offer(edge.toId());
                    }
                }
            }
            
            return result;
        }
    }

    // ==================== 图节点定义 ====================
    
    /**
     * 部门节点
     */
    @lombok.Data
    @Builder
    public static class DeptNode {
        private String deptId;
        private String deptName;
        private String parentDeptId;
        private String leaderUserId;
        private List<String> deputyUserIds;
        private List<String> receiverUserIds;
        private int level;
        private String fullPath;
    }
    
    /**
     * 用户节点
     */
    @lombok.Data
    @Builder
    public static class UserNode {
        private String userId;
        private String userName;
        private String loginName;
        private String deptId;
        private List<String> roleIds;
        private List<String> positionIds;
        private String leaderUserId;
        private List<String> delegateUserIds; // 被委托的用户
        private Map<String, Object> attributes;
    }
    
    /**
     * 角色节点
     */
    @lombok.Data
    @Builder
    public static class RoleNode {
        private String roleId;
        private String roleName;
        private String roleCode;
        private List<String> userIds;
    }
    
    /**
     * 图边
     */
    public record GraphEdge(String fromId, String toId, EdgeType type) {}
    
    /**
     * 边类型
     */
    public enum EdgeType {
        /** 部门-用户关系 */
        DEPT_USER,
        /** 用户-上级关系 */
        USER_LEADER,
        /** 用户-角色关系 */
        USER_ROLE,
        /** 用户-职位关系 */
        USER_POSITION,
        /** 部门-上级部门关系 */
        DEPT_PARENT,
        /** 用户-委托关系 */
        USER_DELEGATE
    }

    // ==================== 上下文操作方法 ====================
    
    /**
     * 获取上下文摘要
     */
    public String getSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("FlowUserContext[");
        sb.append("id=").append(contextId);
        if (flowDimension != null) {
            sb.append(", flow=").append(flowDimension.getProcId())
              .append(":").append(flowDimension.getStepId());
        }
        if (orgDimension != null && orgDimension.getCurrentUserId() != null) {
            sb.append(", user=").append(orgDimension.getCurrentUserId());
        }
        sb.append("]");
        return sb.toString();
    }
    
    /**
     * 创建子上下文（继承当前上下文）
     */
    public FlowUserContext createSubContext(String subStepId) {
        FlowUserContext sub = FlowUserContext.builder()
                .contextId(UUID.randomUUID().toString())
                .flowDimension(flowDimension != null ? FlowDimension.builder()
                        .instId(flowDimension.getInstId())
                        .procId(flowDimension.getProcId())
                        .stepId(subStepId)
                        .previousStepId(flowDimension.getStepId())
                        .starterId(flowDimension.getStarterId())
                        .variables(new HashMap<>(flowDimension.getVariables() != null ? 
                                flowDimension.getVariables() : new HashMap<>()))
                        .build() : null)
                .orgDimension(orgDimension)
                .ruleDimension(ruleDimension != null ? new RuleDimension() : null)
                .graphDimension(graphDimension)
                .createdAt(System.currentTimeMillis())
                .build();
        return sub;
    }
    
    /**
     * 设置流程变量
     */
    public void setVariable(String key, Object value) {
        if (flowDimension != null) {
            if (flowDimension.getVariables() == null) {
                flowDimension.setVariables(new HashMap<>());
            }
            flowDimension.getVariables().put(key, value);
        }
    }
    
    /**
     * 获取流程变量
     */
    public Object getVariable(String key) {
        if (flowDimension != null && flowDimension.getVariables() != null) {
            return flowDimension.getVariables().get(key);
        }
        return null;
    }
    
    /**
     * 设置规则变量
     */
    public void setRuleVariable(String key, Object value) {
        if (ruleDimension != null) {
            if (ruleDimension.getVariables() == null) {
                ruleDimension.setVariables(new HashMap<>());
            }
            ruleDimension.getVariables().put(key, value);
        }
    }
    
    /**
     * 添加执行追踪
     */
    public void addExecutionTrace(String step, String action, Object result) {
        if (ruleDimension != null) {
            ruleDimension.addExecution(step, true, result);
        }
    }
}

package org.flowengine.system.service;

import java.util.Map;

/**
 * IM AI 工作台 Action Mesh 端口（IM-AI-NATIVE-4.0）。
 * 依赖：ActionGatewayActionPort（经 {@code ImAiWorkspaceActionService} 统一走网关）。
 * 被依赖：ImAiWorkspaceController（经典 REST 20+ 端点）、ImAiWorkspaceActionExtension（/action/invoke 路径）。
 * 约束：传统 REST 与 AI 路径同源，统一经 Action Gateway 的 Schema/Policy/风险/HITL/幂等/Outbox/审计闸门；
 * 端口只返回领域结果（含 sourceRefs/dataReady/notice），不承载业务规则。
 *
 * <p>动作映射（21 条冻结 action code）：
 * <ul>
 *   <li>{@link #unreadAggregate(Integer)} → {@code im.unread.aggregate}</li>
 *   <li>{@link #todoList(String, String, Integer)} → {@code im.todo.list}</li>
 *   <li>{@link #digestGenerate(Boolean, Integer)} → {@code im.digest.generate}</li>
 *   <li>{@link #digestSubGet()} → {@code im.digest.sub.get}</li>
 *   <li>{@link #digestHistory(Integer)} → {@code im.digest.history}</li>
 *   <li>{@link #ruleList()} → {@code im.takeover.rule.list}</li>
 *   <li>{@link #auditList(Integer)} → {@code im.ai.audit.list}</li>
 *   <li>{@link #faqList(String)} → {@code im.faq.list}</li>
 *   <li>{@link #recommendReply(String, String, String, Integer)} → {@code im.reply.recommend}</li>
 *   <li>{@link #faqDraft(String, String)} → {@code im.faq.draft}</li>
 *   <li>{@link #faqHit(Long)} → {@code im.faq.hit}</li>
 *   <li>{@link #digestCheck()} → {@code im.digest.check}</li>
 *   <li>{@link #todoPersist(Map)} → {@code im.todo.persist}</li>
 *   <li>{@link #todoComplete(Long)} → {@code im.todo.complete}</li>
 *   <li>{@link #todoRemove(Long)} → {@code im.todo.remove}</li>
 *   <li>{@link #todoSchedule(Map)} → {@code im.todo.schedule}</li>
 *   <li>{@link #digestSubSave(Map)} → {@code im.digest.sub.save}</li>
 *   <li>{@link #ruleSave(Map)} → {@code im.takeover.rule.save}</li>
 *   <li>{@link #ruleDelete(Long)} → {@code im.takeover.rule.delete}</li>
 *   <li>{@link #faqSave(Map)} → {@code im.faq.save}</li>
 *   <li>{@link #faqDelete(Long)} → {@code im.faq.delete}</li>
 * </ul>
 */
public interface ImAiWorkspaceActionPort {

    Map<String, Object> unreadAggregate(Integer limit);

    Map<String, Object> todoList(String sessionId, String status, Integer limit);

    Map<String, Object> digestGenerate(Boolean useModel, Integer limit);

    Map<String, Object> digestSubGet();

    Map<String, Object> digestHistory(Integer limit);

    Map<String, Object> ruleList();

    Map<String, Object> auditList(Integer limit);

    Map<String, Object> faqList(String keyword);

    Map<String, Object> recommendReply(String sessionId, String sessionType, String query, Integer limit);

    Map<String, Object> faqDraft(String question, String context);

    Map<String, Object> faqHit(Long id);

    Map<String, Object> digestCheck();

    Map<String, Object> todoPersist(Map<String, Object> body);

    Map<String, Object> todoComplete(Long id);

    Map<String, Object> todoRemove(Long id);

    Map<String, Object> todoSchedule(Map<String, Object> body);

    Map<String, Object> digestSubSave(Map<String, Object> body);

    Map<String, Object> ruleSave(Map<String, Object> body);

    Map<String, Object> ruleDelete(Long id);

    Map<String, Object> faqSave(Map<String, Object> body);

    Map<String, Object> faqDelete(Long id);
}

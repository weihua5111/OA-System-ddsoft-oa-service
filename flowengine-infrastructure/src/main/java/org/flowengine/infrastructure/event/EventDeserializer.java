package org.flowengine.infrastructure.event;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import org.flowengine.domain.event.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 20260409-ChenWeihua-新增：事件反序列化器
 *
 * 负责将持久化的事件数据反序列化为领域事件对象。
 *
 * @author ChenWeihua
 */
@Component
public class EventDeserializer {

    private static final Logger log = LoggerFactory.getLogger(EventDeserializer.class);

    /**
     * 20260409-ChenWeihua-反序列化事件
     */
    public DomainEvent deserialize(org.flowengine.infrastructure.persistence.po.DomainEventPO po) {
        if (po == null || po.getEventData() == null) {
            return null;
        }

        try {
            JSONObject json = JSONUtil.parseObj(po.getEventData());
            String eventType = po.getEventType();

            return switch (eventType) {
                case "UserCreatedEvent" -> deserializeUserCreatedEvent(po, json);
                case "UserUpdatedEvent" -> deserializeUserUpdatedEvent(po, json);
                case "UserDeletedEvent" -> deserializeUserDeletedEvent(po, json);
                case "RoleCreatedEvent" -> deserializeRoleCreatedEvent(po, json);
                case "DeptCreatedEvent" -> deserializeDeptCreatedEvent(po, json);
                case "MenuCreatedEvent" -> deserializeMenuCreatedEvent(po, json);
                case "TenantCreatedEvent" -> deserializeTenantCreatedEvent(po, json);
                case "TenantStatusChangedEvent" -> deserializeTenantStatusChangedEvent(po, json);
                default -> {
                    log.warn("未知事件类型: {}", eventType);
                    yield null;
                }
            };
        } catch (Exception e) {
            log.error("事件反序列化失败: eventId={}, error={}", po.getEventId(), e.getMessage());
            return null;
        }
    }

    private UserCreatedEvent deserializeUserCreatedEvent(
            org.flowengine.infrastructure.persistence.po.DomainEventPO po, JSONObject json) {
        try {
            return UserCreatedEvent.builder()
                    .source(null)
                    .aggregateId(po.getAggregateId())
                    .version(po.getVersion())
                    .userName(json.getStr("userName"))
                    .nickName(json.getStr("nickName"))
                    .email(json.getStr("email"))
                    .phonenumber(json.getStr("phonenumber"))
                    .deptId(json.getLong("deptId"))
                    .tenantId(json.getStr("tenantId"))
                    .userType(json.getStr("userType"))
                    .createdBy(json.getStr("createdBy"))
                    .build();
        } catch (Exception e) {
            log.error("UserCreatedEvent 反序列化失败", e);
            return null;
        }
    }

    private UserUpdatedEvent deserializeUserUpdatedEvent(
            org.flowengine.infrastructure.persistence.po.DomainEventPO po, JSONObject json) {
        try {
            return UserUpdatedEvent.builder()
                    .source(null)
                    .aggregateId(po.getAggregateId())
                    .version(po.getVersion())
                    .userName(json.getStr("userName"))
                    .nickName(json.getStr("nickName"))
                    .deptId(json.getLong("deptId"))
                    .tenantId(json.getStr("tenantId"))
                    .updateBy(json.getStr("updateBy"))
                    .build();
        } catch (Exception e) {
            log.error("UserUpdatedEvent 反序列化失败", e);
            return null;
        }
    }

    private UserDeletedEvent deserializeUserDeletedEvent(
            org.flowengine.infrastructure.persistence.po.DomainEventPO po, JSONObject json) {
        try {
            return UserDeletedEvent.builder()
                    .source(null)
                    .aggregateId(po.getAggregateId())
                    .version(po.getVersion())
                    .userName(json.getStr("userName"))
                    .tenantId(json.getStr("tenantId"))
                    .deleteBy(json.getStr("deleteBy"))
                    .build();
        } catch (Exception e) {
            log.error("UserDeletedEvent 反序列化失败", e);
            return null;
        }
    }

    private RoleCreatedEvent deserializeRoleCreatedEvent(
            org.flowengine.infrastructure.persistence.po.DomainEventPO po, JSONObject json) {
        try {
            return RoleCreatedEvent.builder()
                    .source(null)
                    .aggregateId(po.getAggregateId())
                    .version(po.getVersion())
                    .roleName(json.getStr("roleName"))
                    .roleKey(json.getStr("roleKey"))
                    .roleSort(json.getInt("roleSort"))
                    .dataScope(json.getStr("dataScope"))
                    .tenantId(json.getStr("tenantId"))
                    .menuIds(json.getJSONArray("menuIds") != null ?
                        json.getJSONArray("menuIds").stream().map(e -> ((Number) e).longValue()).toArray(Long[]::new) : null)
                    .createdBy(json.getStr("createdBy"))
                    .build();
        } catch (Exception e) {
            log.error("RoleCreatedEvent 反序列化失败", e);
            return null;
        }
    }

    private DeptCreatedEvent deserializeDeptCreatedEvent(
            org.flowengine.infrastructure.persistence.po.DomainEventPO po, JSONObject json) {
        try {
            return DeptCreatedEvent.builder()
                    .source(null)
                    .aggregateId(po.getAggregateId())
                    .version(po.getVersion())
                    .deptName(json.getStr("deptName"))
                    .parentId(json.getLong("parentId"))
                    .ancestors(json.getStr("ancestors"))
                    .deptSort(json.getInt("deptSort"))
                    .leader(json.getStr("leader"))
                    .phone(json.getStr("phone"))
                    .email(json.getStr("email"))
                    .tenantId(json.getStr("tenantId"))
                    .createdBy(json.getStr("createdBy"))
                    .build();
        } catch (Exception e) {
            log.error("DeptCreatedEvent 反序列化失败", e);
            return null;
        }
    }

    private MenuCreatedEvent deserializeMenuCreatedEvent(
            org.flowengine.infrastructure.persistence.po.DomainEventPO po, JSONObject json) {
        try {
            return MenuCreatedEvent.builder()
                    .source(null)
                    .aggregateId(po.getAggregateId())
                    .version(po.getVersion())
                    .menuName(json.getStr("menuName"))
                    .parentId(json.getLong("parentId"))
                    .orderNum(json.getInt("orderNum"))
                    .path(json.getStr("path"))
                    .component(json.getStr("component"))
                    .menuType(json.getStr("menuType"))
                    .visible(json.getBool("visible"))
                    .isCache(json.getBool("isCache"))
                    .perms(json.getStr("perms"))
                    .icon(json.getStr("icon"))
                    .tenantId(json.getStr("tenantId"))
                    .createdBy(json.getStr("createdBy"))
                    .build();
        } catch (Exception e) {
            log.error("MenuCreatedEvent 反序列化失败", e);
            return null;
        }
    }

    private TenantCreatedEvent deserializeTenantCreatedEvent(
            org.flowengine.infrastructure.persistence.po.DomainEventPO po, JSONObject json) {
        try {
            return TenantCreatedEvent.builder()
                    .source(null)
                    .aggregateId(po.getAggregateId())
                    .version(po.getVersion())
                    .tenantCode(json.getStr("tenantCode"))
                    .tenantName(json.getStr("tenantName"))
                    .contactName(json.getStr("contactName"))
                    .contactPhone(json.getStr("contactPhone"))
                    .contactEmail(json.getStr("contactEmail"))
                    .build();
        } catch (Exception e) {
            log.error("TenantCreatedEvent 反序列化失败", e);
            return null;
        }
    }

    private TenantStatusChangedEvent deserializeTenantStatusChangedEvent(
            org.flowengine.infrastructure.persistence.po.DomainEventPO po, JSONObject json) {
        try {
            return TenantStatusChangedEvent.builder()
                    .source(null)
                    .aggregateId(po.getAggregateId())
                    .version(po.getVersion())
                    .tenantCode(json.getStr("tenantCode"))
                    .oldStatus(json.getStr("oldStatus"))
                    .newStatus(json.getStr("newStatus"))
                    .reason(json.getStr("reason"))
                    .operator(json.getStr("operator"))
                    .build();
        } catch (Exception e) {
            log.error("TenantStatusChangedEvent 反序列化失败", e);
            return null;
        }
    }
}

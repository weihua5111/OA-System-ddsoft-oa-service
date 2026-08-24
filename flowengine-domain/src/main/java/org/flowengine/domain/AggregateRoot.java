package org.flowengine.domain;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.event.DomainEvent;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * 20260324-陈伟华-新增：DDD 聚合根基类（事件溯源增强版）
 *
 * 聚合根（AggregateRoot）是 DDD 领域驱动设计中的核心概念：
 * 1. 聚合根是聚合（Aggregate）的入口点，负责维护聚合内部的一致性
 * 2. 外部对象只能通过聚合根访问聚合内部的实体和值对象
 * 3. 聚合根负责处理业务不变量（Invariant），确保聚合内所有状态变更都合法
 * 4. 增强版：支持事件溯源（Event Sourcing），记录所有状态变更
 *
 * 设计原则：
 * - 聚合根使用 Long 类型主键（JDK 25 下性能最优）
 * - 聚合根包含创建时间和更新时间，由领域层管理
 * - 聚合根实现序列化接口，支持分布式传输和缓存
 * - 事件溯源：每次状态变更都会产生领域事件
 *
 * @param <T> 聚合根类型（用于类型安全的子类型判断）
 * @author ChenWeihua
 */
@Getter
@Setter
public abstract class AggregateRoot<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 字段声明 ====================
    protected Long id;
    protected LocalDateTime createTime;
    protected String createBy;
    protected LocalDateTime updateTime;
    protected String updateBy;
    protected Long version;
    protected Boolean deleted = false;

    // ==================== 事件溯源增强：未发布的事件列表 ====================
    /**
     * 20260409-ChenWeihua-新增：记录但尚未发布的事件列表
     * 用于事件溯源，确保所有状态变更都有对应的事件
     */
    private transient final List<DomainEvent> uncommittedEvents = new ArrayList<>();

    // ==================== 显式Getter方法（JDK 25 + proc=full兼容）====================
    public Long getId() { return id; }
    public LocalDateTime getCreateTime() { return createTime; }
    public String getCreateBy() { return createBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public String getUpdateBy() { return updateBy; }
    public Long getVersion() { return version; }
    public Boolean getDeleted() { return deleted; }

    /**
     * 获取ID的字符串形式
     * 用于基础设施层与持久化对象的ID转换
     *
     * @return ID字符串，如果ID为null则返回null
     */
    public String getEntityId() {
        return id != null ? id.toString() : null;
    }

    // ==================== 显式Setter方法（JDK 25 + proc=full兼容）====================
    public void setId(Long id) { this.id = id; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public void setVersion(Long version) { this.version = version; }
    public void setDeleted(Boolean deleted) { this.deleted = deleted; }

    // ==================== 事件溯源增强：事件注册方法 ====================

    /**
     * 20260409-ChenWeihua-新增：注册领域事件
     *
     * 当聚合根状态发生变更时，调用此方法记录对应的事件。
     * 事件会在聚合根保存时一并发布到事件总线。
     *
     * @param event 领域事件
     */
    protected void registerEvent(DomainEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("事件不能为空");
        }
        this.uncommittedEvents.add(event);
    }

    /**
     * 20260409-ChenWeihua-新增：获取未提交的事件列表
     *
     * @return 未提交的事件列表（副本）
     */
    public List<DomainEvent> getUncommittedEvents() {
        return new ArrayList<>(this.uncommittedEvents);
    }

    /**
     * 20260409-ChenWeihua-新增：获取未提交事件数量
     *
     * @return 未提交事件数量
     */
    public int getUncommittedEventsCount() {
        return this.uncommittedEvents.size();
    }

    /**
     * 20260409-ChenWeihua-新增：标记所有未提交事件为已发布
     *
     * 通常在事件成功发布到事件总线后调用。
     */
    public void markEventsAsCommitted() {
        this.uncommittedEvents.clear();
    }

    /**
     * 20260409-ChenWeihua-新增：应用单个事件到聚合根（用于事件重放）
     *
     * 子类需要实现此方法来处理事件重放。
     *
     * @param event 领域事件
     */
    public abstract void applyEvent(DomainEvent event);

    /**
     * 20260409-ChenWeihua-新增：遍历所有未提交事件
     *
     * @param action 事件处理动作
     */
    public void forEachUncommittedEvent(Consumer<DomainEvent> action) {
        this.uncommittedEvents.forEach(action);
    }

    // ==================== 原有方法保持不变 ====================

    /**
     * 20260324-陈伟华-初始化聚合根
     * 在创建新的聚合根时调用，设置初始状态
     *
     * @param createBy 创建人
     */
    protected void initAggregate(String createBy) {
        LocalDateTime now = LocalDateTime.now();
        this.createTime = now;
        this.updateTime = now;
        this.createBy = createBy;
        this.updateBy = createBy;
        this.version = 0L;
        this.deleted = false;
    }

    /**
     * 20260324-陈伟华-更新聚合根
     * 每次状态变更时调用，自动更新时间戳和版本号
     *
     * @param updateBy 更新人
     */
    protected void updateAggregate(String updateBy) {
        this.updateTime = LocalDateTime.now();
        this.updateBy = updateBy;
        this.version++;
    }

    /**
     * 20260324-陈伟华-标记聚合根为已删除
     * 执行软删除，保留数据用于审计
     *
     * @param updateBy 操作人
     */
    protected void markDeleted(String updateBy) {
        this.deleted = true;
        this.updateTime = LocalDateTime.now();
        this.updateBy = updateBy;
    }

    /**
     * 20260324-陈伟华-恢复已删除的聚合根
     * 用于误删恢复场景
     *
     * @param updateBy 操作人
     */
    protected void unmarkDeleted(String updateBy) {
        this.deleted = false;
        this.updateTime = LocalDateTime.now();
        this.updateBy = updateBy;
    }

    /**
     * 20260324-陈伟华-获取聚合根类型
     * 用于类型安全的聚合根判断
     *
     * @return 聚合根类型
     */
    protected abstract Class<T> getType();

    /**
     * 20260324-陈伟华-判断是否为同一个聚合根
     * 基于 ID 判断，不比较其他属性
     *
     * @param other 其他聚合根
     * @return true=同一个聚合根
     */
    @SuppressWarnings("unchecked")
    public boolean sameIdentityAs(T other) {
        if (other == null) {
            return false;
        }
        AggregateRoot<T> otherAggregate = (AggregateRoot<T>) other;
        if (this.id == null && otherAggregate.id == null) {
            return this == otherAggregate;
        }
        return Objects.equals(this.id, otherAggregate.id);
    }

    /**
     * 20260324-陈伟华-判断聚合根是否新建（未持久化）
     *
     * @return true=新建
     */
    public boolean isNew() {
        return this.id == null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        AggregateRoot<?> that = (AggregateRoot<?>) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() +
            "{id=" + id +
            ", createTime=" + createTime +
            ", version=" + version +
            ", deleted=" + deleted +
            ", uncommittedEvents=" + uncommittedEvents.size() +
            '}';
    }
}

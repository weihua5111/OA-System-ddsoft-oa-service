package org.flowengine.domain;
import lombok.Getter;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 20260324-陈伟华-新增：DDD 实体基类
 *
 * 实体（Entity）vs 聚合根（AggregateRoot）：
 * - 实体有唯一标识，其生命周期与聚合根独立
 * - 实体不能单独被外部访问，必须通过聚合根
 * - 实体的相等性基于标识（ID），而非属性值
 *
 * 使用场景：
 * - ProcessInstance 内的 Task（任务实体）
 * - Order 内的 OrderItem（订单明细实体）
 *
 * 设计原则：
 * - 实体由其所属聚合根管理，外部代码不应直接创建实体
 * - 实体的状态变更必须通过聚合根的方法完成
 * - 实体可以持有值对象作为属性
 *
 * @param <T> 实体类型
 * @author ChenWeihua
 */
@Getter
public abstract class Entity<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 20260324-陈伟华-实体唯一标识
     * 与聚合根 ID 不同，实体 ID 仅在聚合内部唯一
     */
    private String entityId;

    /**
     * 20260324-陈伟华-所属聚合根ID
     * 用于快速定位实体所属的聚合根
     */
    private Long aggregateId;

    /**
     * 20260324-陈伟华-创建时间
     */
    private LocalDateTime createTime;

    /**
     * 20260324-陈伟华-更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 20260324-陈伟华-实体版本号（乐观锁）
     */
    private Long version;

    /**
     * 20260324-陈伟华-初始化实体
     *
     * @param aggregateId 所属聚合根ID
     * @param entityId 实体唯一标识（可使用 UUID）
     */
    protected void initEntity(Long aggregateId, String entityId) {
        this.aggregateId = aggregateId;
        this.entityId = entityId;
        LocalDateTime now = LocalDateTime.now();
        this.createTime = now;
        this.updateTime = now;
        this.version = 0L;
    }

    /**
     * 20260324-陈伟华-更新实体状态
     * 每次状态变更时调用
     */
    protected void updateEntity() {
        this.updateTime = LocalDateTime.now();
        this.version++;
    }

    /**
     * 20260324-陈伟华-获取实体类型
     *
     * @return 实体类型
     */
    protected abstract Class<T> getType();

    /**
     * 20260324-陈伟华-判断是否为同一实体
     * 基于 entityId 判断
     *
     * @param other 其他实体
     * @return true=同一实体
     */
    @SuppressWarnings("unchecked")
    public boolean sameIdentityAs(T other) {
        if (other == null) {
            return false;
        }
        Entity<T> otherEntity = (Entity<T>) other;
        if (this.entityId == null && otherEntity.entityId == null) {
            return this == otherEntity;
        }
        return Objects.equals(this.entityId, otherEntity.entityId);
    }

    /**
     * 20260324-陈伟华-判断实体是否属于指定聚合根
     *
     * @param aggregateId 聚合根ID
     * @return true=属于
     */
    public boolean belongsTo(Long aggregateId) {
        return Objects.equals(this.aggregateId, aggregateId);
    }

    /**
     * 20260324-陈伟华-判断实体是否新建
     *
     * @return true=新建
     */
    public boolean isNew() {
        return this.entityId == null;
    }

    /**
     * 获取实体ID
     * 用于基础设施层与持久化对象的ID转换
     *
     * @return 实体ID
     */
    public String getEntityId() {
        return this.entityId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        Entity<?> entity = (Entity<?>) o;
        return Objects.equals(entityId, entity.entityId) &&
               Objects.equals(aggregateId, entity.aggregateId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(entityId, aggregateId);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() +
            "{entityId=" + entityId +
            ", aggregateId=" + aggregateId +
            ", version=" + version +
            '}';
    }
}

package org.flowengine.domain;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

/**
 * 20260324-陈伟华-新增：DDD 值对象基类
 *
 * 值对象（ValueObject）特征：
 * 1. 没有唯一标识，通过属性值确定其身份
 * 2. 不可变（Immutable），创建后不能修改
 * 3. 两个属性值相同的值对象被视为相等
 * 4. 用于表示领域的度量或描述性概念
 *
 * 与实体的区别：
 * | 特性       | 值对象           | 实体              |
 * |-----------|-----------------|------------------|
 * | 标识       | 无（通过属性确定） | 有（ID）          |
 * | 可变性      | 不可变           | 可变              |
 * | 相等性判断   | 属性值           | ID               |
 * | 生命周期    | 依附其他对象      | 有独立生命周期     |
 *
 * 使用场景：
 * - Money（金额）：amount + currency
 * - Address（地址）：province + city + district + street
 * - ProcessStatus（流程状态）：code + description
 *
 * 设计原则：
 * - 值对象应该是完整的、自包含的
 * - 值对象的方法应该返回新的值对象（不变性）
 * - 值对象可以持有其他值对象
 *
 * @author ChenWeihua
 */
@Getter
public abstract class ValueObject<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 20260324-陈伟华-值对象序列化标识
     * 用于 JSON 序列化时输出有意义的值
     *
     * @return 值对象的序列化表示
     */
    @JsonValue
    public abstract Object getValue();

    /**
     * 20260324-陈伟华-获取值对象的组件值
     * 子类实现此方法返回比较用的组件
     *
     * @return 值对象的所有属性值组成的数组
     */
    protected abstract Object[] getValueComponents();

    /**
     * 20260324-陈伟华-获取值对象的类型
     *
     * @return 值对象类型
     */
    protected abstract Class<T> getType();

    /**
     * 20260324-陈伟华-判断是否为同一值对象
     * 值对象通过属性值比较，而非引用
     *
     * @param other 其他值对象
     * @return true=相等
     */
    @SuppressWarnings("unchecked")
    public boolean sameValueAs(T other) {
        if (other == null) {
            return false;
        }
        if (this.getClass() != other.getClass()) {
            return false;
        }
        ValueObject<T> otherValue = (ValueObject<T>) other;
        return Objects.deepEquals(this.getValueComponents(), otherValue.getValueComponents());
    }

    /**
     * 20260324-陈伟华-创建值对象的副本
     * 由于值对象不可变，此方法返回自身
     *
     * @return 值对象副本（实际为自身）
     */
    @SuppressWarnings("unchecked")
    public T copy() {
        try {
            return (T) this.getClass().getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            throw new UnsupportedOperationException("值对象必须具有无参构造函数", e);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        return sameValueAs((T) o);
    }

    @Override
    public int hashCode() {
        return Objects.hash(getValueComponents());
    }

    @Override
    public String toString() {
        Object value = getValue();
        return getClass().getSimpleName() + "{" + value + "}";
    }
}

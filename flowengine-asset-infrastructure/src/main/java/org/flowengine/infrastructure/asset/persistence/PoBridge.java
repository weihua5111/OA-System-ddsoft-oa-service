package org.flowengine.infrastructure.asset.persistence;

import org.springframework.beans.BeanUtils;

import java.util.List;

/**
 * PO 与领域实体的字段搬运。20261219-chenweihua：只在两者字段同名同类型时静默拷贝，
 * 避免为每个表手写一份逐字段转换；类型不同的字段由具体仓储实现显式处理。
 */
public final class PoBridge {

    private PoBridge() {
    }

    public static <P, E> E toDomain(P po, Class<E> type) {
        if (po == null) {
            return null;
        }
        try {
            E entity = type.getDeclaredConstructor().newInstance();
            BeanUtils.copyProperties(po, entity);
            return entity;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("领域实体无法实例化：" + type.getName(), e);
        }
    }

    public static <P, E> P toPo(E entity, Class<P> type) {
        if (entity == null) {
            return null;
        }
        try {
            P po = type.getDeclaredConstructor().newInstance();
            BeanUtils.copyProperties(entity, po);
            return po;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("持久化对象无法实例化：" + type.getName(), e);
        }
    }

    public static <P, E> List<E> toDomains(List<P> pos, Class<E> type) {
        if (pos == null) {
            return List.of();
        }
        return pos.stream().map(po -> toDomain(po, type)).toList();
    }
}

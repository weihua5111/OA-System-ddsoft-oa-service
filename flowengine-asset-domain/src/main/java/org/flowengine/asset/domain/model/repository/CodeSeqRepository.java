package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.CodeSeq;

/**
 * 号段端口。20261219-chenweihua：nextValue 在仓储实现内完成「原子更新 + 冲突重试」，
 * 不让先查后写漏到应用层；领域层不感知数据库锁与唯一索引。
 */
public interface CodeSeqRepository {

    long nextValue(CodeSeq seed);
}

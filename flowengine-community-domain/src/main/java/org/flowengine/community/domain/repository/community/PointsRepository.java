package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.PointsAccount;
import org.flowengine.community.domain.model.community.aggregate.PointsRecord;

import java.util.List;
import java.util.Map;

/**
 * 积分账户与流水持久化端口。
 *
 * <p>积分变更均为 Mapper 上的 SQL 原子操作（条件更新），端口按业务语义暴露，
 * Wrapper / PO / Mapper 全部留在 infrastructure 适配器。
 */
public interface PointsRepository {

    PointsAccount findAccountByUserId(Long userId);

    long countAccountByUserId(Long userId);

    void insertAccount(PointsAccount account);

    int freezePoints(Long userId, int amount);

    int settleFrozen(Long userId, int amount);

    int debitFromFrozen(Long userId, int amount);

    int creditToTotal(Long userId, int amount);

    int debitAvailable(Long userId, int amount);

    void insertRecord(PointsRecord record);

    List<Map<String, Object>> selectRecordsByUserId(Long userId, int offset, int limit);

    int countRecordsByUserId(Long userId);
}

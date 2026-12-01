package org.flowengine.home.domain.repository;

import org.flowengine.home.domain.model.home.view.UserOftenSummary;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 常用联系人仓储接口（领域层端口）。
 *
 * <p>{@code selectByUserId} 返回 {@link UserOftenSummary}，
 * 同样为跨表视图结果——列表展示是 read-model，不应反向侵入聚合。
 */
public interface UserOftenRepository {

    /** 分页查询用户常用联系人视图，按 use_count DESC 排序 */
    List<UserOftenSummary> selectByUserId(String userId, String keyword, int offset, int limit);

    /** 统计常用联系人总数 */
    int countByUserId(String userId);

    /** 取回该用户全部有效常用 ID，用于 Redis 存量名单回填 DB 前的差异比对 */
    List<String> selectAllIdsByUserId(String userId);

    /** 检查 (userId, oftenUserId) 是否已加入常用 */
    boolean exists(String userId, String oftenUserId);

    /** use_count +1；返回是否成功 */
    boolean touchUseCount(String userId, String oftenUserId, java.time.LocalDateTime lastUseTime);

    /** 幂等加入常用（已存在则自动 use_count+1） */
    boolean add(String userId, String oftenUserId, String oftenUserName, String createBy);

    /** 逻辑删除单条；返回是否成功 */
    boolean remove(String userId, String oftenUserId);

    /** 清空（逻辑删除全部） */
    boolean clear(String userId);

    /**
     * 先清空再批量 upsert 新名单；返回最终影响行数（delete + insert）。
     * 批量 INSERT 在 sys_user 真实存在的用户范围内 upsert。
     */
    int replaceAll(String userId, List<String> userIds, String createBy);
}

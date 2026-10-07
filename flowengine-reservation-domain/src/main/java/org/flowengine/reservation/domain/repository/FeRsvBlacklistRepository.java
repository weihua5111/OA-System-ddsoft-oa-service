package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvBlacklist;

import java.util.List;

/**
 * 限制名单仓储。
 * 20261007-chenweihua：名单的判定口径必须只有一处——
 * 「这个人现在能不能下单」由本仓储的 {@link #countActive} 回答，
 * 下单校验里只问结果，不在别处写 {@code punish_end > now()} 这类条件，
 * 否则一处忘了判过期，用户就会被无限期限制且毫无提示。
 */
public interface FeRsvBlacklistRepository {

    /**
     * 写入名单。
     *
     * @param blacklist 名单条目
     * @return 影响行数
     */
    int insert(FeRsvBlacklist blacklist);

    /**
     * 更新名单（解除 / 累计次数）。
     *
     * @param blacklist 名单条目，必须带 id
     * @return 影响行数
     */
    int update(FeRsvBlacklist blacklist);

    /**
     * 统计生效中的限制条数。
     *
     * @param userId     用户主键，外部人员传 null
     * @param externalKey 外部人员手机号，内部员工传 null
     * @param serviceId  服务主键，为空表示只看全系统级限制
     * @param now        当前时间
     * @return 生效中的条数，大于 0 即应拒绝下单
     */
    long countActive(Long userId, String externalKey, Long serviceId, java.time.LocalDateTime now);

    /**
     * 取生效中的限制条目。
     *
     * @param userId     用户主键
     * @param externalKey 外部人员手机号
     * @param now        当前时间
     * @return 生效条目列表
     */
    List<FeRsvBlacklist> listActive(Long userId, String externalKey, java.time.LocalDateTime now);
}

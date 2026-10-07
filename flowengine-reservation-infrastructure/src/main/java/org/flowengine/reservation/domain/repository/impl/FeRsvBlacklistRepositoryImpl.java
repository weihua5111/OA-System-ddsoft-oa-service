package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvBlacklist;
import org.flowengine.reservation.domain.repository.FeRsvBlacklistRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvBlacklistMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 限制名单仓储实现。
 * 20261007-chenweihua：生效判定统一为
 * 「status = active 且 punish_end 为空或晚于当前时间」。
 *
 * <p>为什么把 punish_end 的判断写在这里而不是靠定时任务改状态：
 * 定时任务可能没跑、可能延迟，而「名单到期就该自动放行」是用户能直接感知的体验。
 * 双保险：查询层判时间，定时任务只负责把过期条目标成 expired 供后台展示。
 */
@Repository
@RequiredArgsConstructor
public class FeRsvBlacklistRepositoryImpl implements FeRsvBlacklistRepository {

    private final FeRsvBlacklistMapper blacklistMapper;

    private static final String NOT_DELETED = "0";
    private static final String ACTIVE = "active";

    @Override
    public int insert(FeRsvBlacklist blacklist) {
        return blacklistMapper.insert(blacklist);
    }

    @Override
    public int update(FeRsvBlacklist blacklist) {
        LambdaUpdateWrapper<FeRsvBlacklist> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvBlacklist::getId, blacklist.getId())
            .eq(FeRsvBlacklist::getDelFlag, NOT_DELETED);
        return blacklistMapper.update(blacklist, wrapper);
    }

    @Override
    public long countActive(Long userId, String externalKey, Long serviceId, LocalDateTime now) {
        LambdaQueryWrapper<FeRsvBlacklist> wrapper = buildActiveWrapper(userId, externalKey, now);
        // 服务级限制与全系统级限制（service_id 为空）都算命中：
        // 只查服务级会漏掉「全系统封禁」，只查全系统级会漏掉「这个服务单独封了他」
        if (serviceId == null) {
            wrapper.isNull(FeRsvBlacklist::getServiceId);
        } else {
            wrapper.and(w -> w.isNull(FeRsvBlacklist::getServiceId)
                .or().eq(FeRsvBlacklist::getServiceId, serviceId));
        }
        return blacklistMapper.selectCount(wrapper);
    }

    @Override
    public List<FeRsvBlacklist> listActive(Long userId, String externalKey, LocalDateTime now) {
        LambdaQueryWrapper<FeRsvBlacklist> wrapper = buildActiveWrapper(userId, externalKey, now);
        wrapper.orderByDesc(FeRsvBlacklist::getCreateTime);
        return blacklistMapper.selectList(wrapper);
    }

    /**
     * 构造生效名单的基础条件。
     * 20261007-chenweihua：内部员工按 user_id 匹配、外部人员按 external_key（手机号）匹配，
     * 两者取「或」——同一部手机号既可能对应员工账号也可能对应外部记录，
     * 只要命中任一条就应拦截，漏判的代价是被限制的人还能继续占号。
     */
    private LambdaQueryWrapper<FeRsvBlacklist> buildActiveWrapper(Long userId, String externalKey,
                                                                  LocalDateTime now) {
        LambdaQueryWrapper<FeRsvBlacklist> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvBlacklist::getStatus, ACTIVE)
            .eq(FeRsvBlacklist::getDelFlag, NOT_DELETED)
            .and(w -> w.isNull(FeRsvBlacklist::getPunishEnd)
                .or().gt(FeRsvBlacklist::getPunishEnd, now));
        boolean hasUser = userId != null;
        boolean hasKey = StringUtils.isNotBlank(externalKey);
        if (hasUser && hasKey) {
            wrapper.and(w -> w.eq(FeRsvBlacklist::getUserId, userId)
                .or().eq(FeRsvBlacklist::getExternalKey, externalKey.trim()));
        } else if (hasUser) {
            wrapper.eq(FeRsvBlacklist::getUserId, userId);
        } else if (hasKey) {
            wrapper.eq(FeRsvBlacklist::getExternalKey, externalKey.trim());
        } else {
            // 既没有 userId 也没有手机号时给恒假条件：返回 0 条而不是全表，
            // 否则调用方会误以为「所有人都被限制」
            wrapper.eq(FeRsvBlacklist::getId, -1L);
        }
        return wrapper;
    }
}

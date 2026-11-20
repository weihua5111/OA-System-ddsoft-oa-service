package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.Notify;
import org.flowengine.oaproject.task.domain.ct.repository.NotifyRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtNotifyPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtNotifyMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 20261116-chenweihua：通知仓储实现（ct 重构 T0-07）
 * mergeKey 判重一次批量查询（根治旧每用户每档查通知表的 N+1）。
 */
@Repository
@RequiredArgsConstructor
public class NotifyRepositoryImpl implements NotifyRepository {

    private final CtNotifyMapper mapper;

    @Override
    public Long save(Notify notify) {
        CtNotifyPO po = new CtNotifyPO();
        BeanUtils.copyProperties(notify, po);
        mapper.insert(po);
        notify.setId(po.getId());
        return po.getId();
    }

    @Override
    public Set<String> existingMergeKeys(Collection<String> mergeKeys) {
        if (mergeKeys == null || mergeKeys.isEmpty()) {
            return Set.of();
        }
        LambdaQueryWrapper<CtNotifyPO> w = new LambdaQueryWrapper<>();
        w.in(CtNotifyPO::getMergeKey, mergeKeys).select(CtNotifyPO::getMergeKey);
        return mapper.selectList(w).stream().map(CtNotifyPO::getMergeKey).collect(Collectors.toSet());
    }

    @Override
    public List<Notify> findUnreadByUser(Long userId, int limit) {
        LambdaQueryWrapper<CtNotifyPO> w = new LambdaQueryWrapper<>();
        w.eq(CtNotifyPO::getUserId, userId).eq(CtNotifyPO::getReadFlag, 0)
                .orderByDesc(CtNotifyPO::getCreateTime)
                .last("limit " + Math.min(Math.max(limit, 1), 200));
        return mapper.selectList(w).stream().map(po -> {
            Notify e = new Notify();
            BeanUtils.copyProperties(po, e);
            return e;
        }).toList();
    }

    @Override
    public int markRead(Long notifyId, Long userId) {
        LambdaUpdateWrapper<CtNotifyPO> w = new LambdaUpdateWrapper<>();
        w.eq(CtNotifyPO::getId, notifyId).eq(CtNotifyPO::getUserId, userId)
                .eq(CtNotifyPO::getReadFlag, 0)
                .set(CtNotifyPO::getReadFlag, 1)
                .set(CtNotifyPO::getReadTime, LocalDateTime.now());
        return mapper.update(null, w);
    }
}
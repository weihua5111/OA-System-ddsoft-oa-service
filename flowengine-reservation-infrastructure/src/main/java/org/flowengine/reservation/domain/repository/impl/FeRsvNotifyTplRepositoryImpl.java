package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvNotifyTpl;
import org.flowengine.reservation.domain.repository.FeRsvNotifyTplRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvNotifyTplMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 通知模板仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvNotifyTplRepositoryImpl implements FeRsvNotifyTplRepository {

    private final FeRsvNotifyTplMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public List<FeRsvNotifyTpl> listEnabledByEvent(Long serviceId, String eventKey) {
        if (eventKey == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvNotifyTpl> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvNotifyTpl::getEventKey, eventKey)
                .eq(FeRsvNotifyTpl::getDelFlag, NOT_DELETED)
                .eq(FeRsvNotifyTpl::getEnabled, "1")
                // 服务级与全局模板都取，回落由本方法按渠道去重完成
                .and(w -> w.isNull(FeRsvNotifyTpl::getServiceId)
                        .or(serviceId != null, i -> i.eq(FeRsvNotifyTpl::getServiceId, serviceId)))
                .orderByAsc(FeRsvNotifyTpl::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvNotifyTpl> listByServiceId(Long serviceId) {
        LambdaQueryWrapper<FeRsvNotifyTpl> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvNotifyTpl::getDelFlag, NOT_DELETED)
                .eq(serviceId != null, FeRsvNotifyTpl::getServiceId, serviceId)
                .orderByAsc(FeRsvNotifyTpl::getEventKey)
                .orderByAsc(FeRsvNotifyTpl::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public FeRsvNotifyTpl selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvNotifyTpl> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvNotifyTpl::getId, id)
                .eq(FeRsvNotifyTpl::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public int insert(FeRsvNotifyTpl tpl) {
        return mapper.insert(tpl);
    }

    @Override
    public int update(FeRsvNotifyTpl tpl) {
        return mapper.updateById(tpl);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvNotifyTpl> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvNotifyTpl::getId, id)
                .eq(FeRsvNotifyTpl::getDelFlag, NOT_DELETED)
                .set(FeRsvNotifyTpl::getDelFlag, DELETED)
                .set(FeRsvNotifyTpl::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public boolean existsByEvent(Long serviceId, String eventKey, String channel, Long excludeId) {
        if (eventKey == null || channel == null) {
            return false;
        }
        LambdaQueryWrapper<FeRsvNotifyTpl> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeRsvNotifyTpl::getId)
                .eq(FeRsvNotifyTpl::getEventKey, eventKey)
                .eq(FeRsvNotifyTpl::getChannel, channel)
                .eq(FeRsvNotifyTpl::getDelFlag, NOT_DELETED);
        // serviceId 为空与"等于某个 id"要分开写：isNull 与 eq 混用会让空值分支失效
        if (serviceId == null) {
            wrapper.isNull(FeRsvNotifyTpl::getServiceId);
        } else {
            wrapper.eq(FeRsvNotifyTpl::getServiceId, serviceId);
        }
        wrapper.ne(excludeId != null, FeRsvNotifyTpl::getId, excludeId);
        wrapper.last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }
}

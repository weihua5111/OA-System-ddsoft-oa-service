package org.flowengine.reservation.infrastructure.repository.impl;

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
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvNotifyTplConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvNotifyTplPO;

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
        LambdaQueryWrapper<FeRsvNotifyTplPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvNotifyTplPO::getEventKey, eventKey)
                .eq(FeRsvNotifyTplPO::getDelFlag, NOT_DELETED)
                .eq(FeRsvNotifyTplPO::getEnabled, "1")
                // 服务级与全局模板都取，回落由本方法按渠道去重完成
                .and(w -> w.isNull(FeRsvNotifyTplPO::getServiceId)
                        .or(serviceId != null, i -> i.eq(FeRsvNotifyTplPO::getServiceId, serviceId)))
                .orderByAsc(FeRsvNotifyTplPO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvNotifyTplConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvNotifyTpl> listByServiceId(Long serviceId) {
        LambdaQueryWrapper<FeRsvNotifyTplPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvNotifyTplPO::getDelFlag, NOT_DELETED)
                .eq(serviceId != null, FeRsvNotifyTplPO::getServiceId, serviceId)
                .orderByAsc(FeRsvNotifyTplPO::getEventKey)
                .orderByAsc(FeRsvNotifyTplPO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvNotifyTplConverter::toDomain).toList();
    }

    @Override
    public FeRsvNotifyTpl selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvNotifyTplPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvNotifyTplPO::getId, id)
                .eq(FeRsvNotifyTplPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvNotifyTplConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int insert(FeRsvNotifyTpl tpl) {
        return mapper.insert(FeRsvNotifyTplConverter.toPO(tpl));
    }

    @Override
    public int update(FeRsvNotifyTpl tpl) {
        return mapper.updateById(FeRsvNotifyTplConverter.toPO(tpl));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvNotifyTplPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvNotifyTplPO::getId, id)
                .eq(FeRsvNotifyTplPO::getDelFlag, NOT_DELETED)
                .set(FeRsvNotifyTplPO::getDelFlag, DELETED)
                .set(FeRsvNotifyTplPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvNotifyTplConverter.toPO(null), wrapper);
    }

    @Override
    public boolean existsByEvent(Long serviceId, String eventKey, String channel, Long excludeId) {
        if (eventKey == null || channel == null) {
            return false;
        }
        LambdaQueryWrapper<FeRsvNotifyTplPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeRsvNotifyTplPO::getId)
                .eq(FeRsvNotifyTplPO::getEventKey, eventKey)
                .eq(FeRsvNotifyTplPO::getChannel, channel)
                .eq(FeRsvNotifyTplPO::getDelFlag, NOT_DELETED);
        // serviceId 为空与"等于某个 id"要分开写：isNull 与 eq 混用会让空值分支失效
        if (serviceId == null) {
            wrapper.isNull(FeRsvNotifyTplPO::getServiceId);
        } else {
            wrapper.eq(FeRsvNotifyTplPO::getServiceId, serviceId);
        }
        wrapper.ne(excludeId != null, FeRsvNotifyTplPO::getId, excludeId);
        wrapper.last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }
}

package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvSlot;
import org.flowengine.reservation.domain.repository.FeRsvSlotRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvSlotMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvSlotConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvSlotPO;

/**
 * 时段库存仓储实现。
 * 20261007-chenweihua：扣减一律转调Mapper 的条件更新 SQL，
 * 这里不做任何「先 select 再 updateById」的兜底——那等于把超卖的口子重新打开。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvSlotRepositoryImpl implements FeRsvSlotRepository {

    private final FeRsvSlotMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 单次占用的份数上限：挡住明显异常的入参（如前端传了 999999） */
    private static final int MAX_QUANTITY = 1000;

    @Override
    public int reserve(Long slotId, int count) {
        if (slotId == null) {
            return 0;
        }
        return mapper.reserve(slotId, normalizeQuantity(count));
    }

    @Override
    public int reserveAll(List<Long> slotIds, int count) {
        // 空列表必须提前返回：VALUES () 是非法 SQL，会在拼接阶段就报错，
        // 而「没选时段」是业务上合法的空操作，不该变成异常
        if (slotIds == null || slotIds.isEmpty()) {
            return 0;
        }
        return mapper.reserveAll(slotIds, normalizeQuantity(count));
    }

    @Override
    public int release(Long slotId, int count) {
        if (slotId == null) {
            return 0;
        }
        return mapper.release(slotId, normalizeQuantity(count));
    }

    @Override
    public int releaseAll(List<Long> slotIds, int count) {
        if (slotIds == null || slotIds.isEmpty()) {
            return 0;
        }
        return mapper.releaseAll(slotIds, normalizeQuantity(count));
    }

    @Override
    public FeRsvSlot selectById(Long id) {
        if (id == null) {
            return null;
        }
        return mapper.selectStock(id);
    }

    @Override
    public List<FeRsvSlot> listByServiceAndDate(Long serviceId, Long resourceId,
                                                LocalDate dateFrom, LocalDate dateTo) {
        if (serviceId == null || dateFrom == null || dateTo == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvSlotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotPO::getServiceId, serviceId)
                .eq(FeRsvSlotPO::getDelFlag, NOT_DELETED)
                .ge(FeRsvSlotPO::getSlotDate, dateFrom)
                .le(FeRsvSlotPO::getSlotDate, dateTo)
                // resource_id 为空是服务级公共库存，任何资源都能看见；
                // 只按入参 eq 会把公共库存整体漏掉，前台表现为「一个时段都没有」
                .and(w -> w.isNull(FeRsvSlotPO::getResourceId)
                        .or(resourceId != null, i -> i.eq(FeRsvSlotPO::getResourceId, resourceId)))
                // 前台时段选择器必须按时间正序铺格子，顺序错了用户看到的就是乱序
                .orderByAsc(FeRsvSlotPO::getSlotDate)
                .orderByAsc(FeRsvSlotPO::getStartTime);
        return mapper.selectList(wrapper).stream().map(FeRsvSlotConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvSlot> listExisting(Long serviceId, Long resourceId, LocalDate date) {
        if (serviceId == null || date == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvSlotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotPO::getServiceId, serviceId)
                .eq(FeRsvSlotPO::getDelFlag, NOT_DELETED)
                .eq(FeRsvSlotPO::getSlotDate, date)
                .and(w -> w.isNull(FeRsvSlotPO::getResourceId)
                        .or(resourceId != null, i -> i.eq(FeRsvSlotPO::getResourceId, resourceId)));
        return mapper.selectList(wrapper).stream().map(FeRsvSlotConverter::toDomain).toList();
    }

    @Override
    public int insertBatch(List<FeRsvSlot> slots) {
        if (slots == null || slots.isEmpty()) {
            return 0;
        }
        return mapper.insertBatch(slots);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvSlotPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvSlotPO::getId, id)
                .eq(FeRsvSlotPO::getDelFlag, NOT_DELETED)
                .set(FeRsvSlotPO::getDelFlag, DELETED)
                .set(FeRsvSlotPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvSlotConverter.toPO(null), wrapper);
    }

    /**
     * 份数夹紧。
     * 下界取 1：传 0 或负数会让条件更新恒成立，等于凭空放行一次占用。
     */
    private static int normalizeQuantity(int count) {
        if (count <= 0) {
            return 1;
        }
        return Math.min(count, MAX_QUANTITY);
    }
}

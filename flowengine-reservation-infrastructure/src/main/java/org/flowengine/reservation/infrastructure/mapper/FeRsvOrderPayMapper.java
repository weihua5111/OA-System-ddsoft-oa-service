package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.reservation.domain.entity.FeRsvOrderPay;

/**
 * 支付/退费流水 Mapper。状态推进带期望状态谓词（XML），防并发回退。
 */
@Mapper
public interface FeRsvOrderPayMapper extends BaseMapper<FeRsvOrderPay> {

    int transitionStatus(@Param("id") Long id, @Param("expect") String expectStatus,
                         @Param("next") String nextStatus, @Param("timePoint") java.time.LocalDateTime timePoint,
                         @Param("operatorUserId") Long operatorUserId);
}

package org.flowengine.admin.application.market.service;

import org.flowengine.admin.application.market.dto.*;
import org.flowengine.admin.application.market.vo.PriceDetailVO;
import org.flowengine.common.result.PageResult;
import org.flowengine.admin.domain.model.market.entity.PriceEntity;

import java.util.List;

/**
 * 价格管理服务接口
 *
 * @author ChenWeihua
 */
public interface IPriceService {

    PageResult<PriceEntity> page(PricePageDTO dto);

    PriceDetailVO getById(Long id);

    Long create(PriceCreateDTO dto);

    boolean update(PriceUpdateDTO dto);

    boolean delete(Long id);

    Long copy(Long id);

    boolean updateStatus(Long id, String status);

    List<PriceEntity> listByProductId(Long productId);
}
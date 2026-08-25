package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.OaProductOrderRefundBo;
import org.flowengine.market.admin.domain.entity.OaProductOrderRefund;

/**
 * 产品订单退款 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IOaProductOrderRefundService {

    /**
     * 分页查询退款列表
     */
    IPage<OaProductOrderRefund> queryPageList(OaProductOrderRefundBo bo);

    /**
     * 获取退款详情
     */
    OaProductOrderRefund getById(String id);

    /**
     * 申请退款
     */
    Boolean insert(OaProductOrderRefundBo bo);

    /**
     * 修改退款
     */
    Boolean update(OaProductOrderRefundBo bo);

    /**
     * 删除退款
     */
    Boolean deleteById(String id);

    /**
     * 同意退款
     */
    Boolean approveRefund(String id);
}

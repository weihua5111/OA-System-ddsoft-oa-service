package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.OaProductOrderWriteOffBo;
import org.flowengine.market.admin.domain.entity.OaProductOrderWriteOff;

/**
 * 产品订单核销 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IOaProductOrderWriteOffService {

    /**
     * 分页查询核销列表
     */
    IPage<OaProductOrderWriteOff> queryPageList(OaProductOrderWriteOffBo bo);

    /**
     * 获取核销详情
     */
    OaProductOrderWriteOff getById(String id);

    /**
     * 核销/反核销
     */
    Boolean insert(OaProductOrderWriteOffBo bo);

    /**
     * 删除核销记录
     */
    Boolean deleteById(String id);
}

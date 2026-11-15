package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRfq;

import java.util.Collection;

/**
 * 询价单仓储端口（契约 02 §2.2）。
 */
public interface FePartnerRfqRepository {

    /** 分页（owner/dept 范围由应用服务收敛后传入 ownerId/deptId 过滤，此处按条件查询） */
    PageResult<FePartnerRfq> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                  String title, String rfqNo, String status, String category,
                                  String sort, String orderDirection);

    FePartnerRfq selectById(Long id);

    /** 未删除记录中单号计数（唯一性校验） */
    int countByRfqNo(String rfqNo);

    Long insert(FePartnerRfq rfq);

    /** 乐观锁更新，返回受影响行数（0=版本冲突） */
    int update(FePartnerRfq rfq);

    int deleteByIds(Collection<Long> ids);
}
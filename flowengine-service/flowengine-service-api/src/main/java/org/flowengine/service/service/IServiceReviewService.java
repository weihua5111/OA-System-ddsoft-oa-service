package org.flowengine.service.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.IService;
import org.flowengine.service.domain.bo.ServiceReviewBo;
import org.flowengine.service.domain.entity.ServiceReview;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 服务评价Service接口
 */
public interface IServiceReviewService extends IService<ServiceReview> {

    /**
     * 分页查询评价
     */
    IPage<ServiceReview> queryPageList(ServiceReviewBo bo);

    /**
     * 查询评价详情
     */
    ServiceReview queryById(Long id);

    /**
     * 根据工单ID查询评价
     */
    ServiceReview queryByOrderId(Long orderId);

    /**
     * 提交评价
     */
    Long insertByBo(ServiceReviewBo bo, Long userId, String userName);

    /**
     * 修改评价
     */
    Boolean updateByBo(ServiceReviewBo bo);

    /**
     * 删除评价
     */
    Boolean deleteById(Long id);

    /**
     * 商家回复
     */
    Boolean reply(Long id, String replyContent, Long replyUserId, String replyUserName);

    /**
     * 获取评价统计
     */
    Map<String, Object> getStatistics();

    /**
     * 获取评分统计
     */
    Map<String, BigDecimal> getRatingStatistics();

    /**
     * 获取评分分布
     */
    Map<Integer, Long> getRatingDistribution();

    /**
     * 批量删除评价
     */
    Boolean deleteByIds(List<Long> ids);
}

package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaServiceReviewPO;

import java.util.List;
import java.util.Map;

/**
 * 服务评价 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaServiceReviewMapper extends BaseMapper<OaServiceReviewPO> {

    /**
     * 分页查询评价列表
     */
    IPage<OaServiceReviewPO> selectReviewPage(Page<?> page,
                                               @Param("serviceId") String serviceId,
                                               @Param("userId") String userId,
                                               @Param("status") String status,
                                               @Param("rating") Integer rating);

    /**
     * 根据服务ID查询评价列表
     */
    List<OaServiceReviewPO> selectByServiceId(@Param("serviceId") String serviceId,
                                              @Param("status") String status);

    /**
     * 统计服务评分
     */
    Map<String, Object> selectServiceRatingStat(@Param("serviceId") String serviceId);

    /**
     * 统计用户评价数量
     */
    int countByUserId(@Param("userId") String userId);

    /**
     * 更新评价状态
     */
    int updateReviewStatus(@Param("id") String id, @Param("status") String status);

    /**
     * 增加点赞数
     */
    int incrementLikeCount(@Param("id") String id);

    /**
     * 查询服务的平均评分
     */
    Double selectAvgRating(@Param("serviceId") String serviceId);

    /**
     * 查询评价数量统计
     */
    Map<String, Object> selectReviewCountStat(@Param("serviceId") String serviceId);
}

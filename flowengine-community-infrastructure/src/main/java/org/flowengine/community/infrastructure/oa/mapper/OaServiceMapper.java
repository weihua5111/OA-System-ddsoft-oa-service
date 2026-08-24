package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaServicePO;

import java.util.List;
import java.util.Map;

/**
 * 服务管理 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaServiceMapper extends BaseMapper<OaServicePO> {

    /**
     * 分页查询服务列表
     */
    IPage<OaServicePO> selectServicePage(Page<?> page,
                                         @Param("keyword") String keyword,
                                         @Param("status") Integer status,
                                         @Param("type") String type,
                                         @Param("level") String level,
                                         @Param("categoryId") String categoryId,
                                         @Param("isRecommend") Integer isRecommend,
                                         @Param("isHot") Integer isHot,
                                         @Param("isNew") Integer isNew,
                                         @Param("isFree") Integer isFree);

    /**
     * 根据ID查询服务详情
     */
    OaServicePO selectServiceDetailById(@Param("id") String id);

    /**
     * 生成服务流水号
     */
    String selectServiceSerialNo();

    /**
     * 更新服务状态
     */
    int updateServiceStatus(@Param("id") String id, @Param("status") Integer status);

    /**
     * 逻辑删除服务
     */
    int deleteServiceByLogic(@Param("id") String id);

    /**
     * 增加浏览次数
     */
    int incrementViewCount(@Param("id") String id);

    /**
     * 增加使用次数
     */
    int incrementUseCount(@Param("id") String id);

    /**
     * 增加收藏次数
     */
    int incrementFavoriteCount(@Param("id") String id);

    /**
     * 减少收藏次数
     */
    int decrementFavoriteCount(@Param("id") String id);

    /**
     * 查询推荐服务列表
     */
    List<OaServicePO> selectRecommendServices(@Param("limit") int limit);

    /**
     * 查询热门服务列表
     */
    List<OaServicePO> selectHotServices(@Param("limit") int limit);

    /**
     * 查询最新服务列表
     */
    List<OaServicePO> selectNewServices(@Param("limit") int limit);

    /**
     * 统计服务数量
     */
    Map<String, Object> selectServiceCountStat(@Param("categoryId") String categoryId);

    /**
     * 更新API使用次数
     */
    int incrementApiUsedCount(@Param("id") String id, @Param("count") int count);
}

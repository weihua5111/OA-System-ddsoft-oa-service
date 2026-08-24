package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaPlatformPO;

import java.util.List;
import java.util.Map;

/**
 * 平台管理 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaPlatformMapper extends BaseMapper<OaPlatformPO> {

    /**
     * 分页查询平台列表
     */
    IPage<OaPlatformPO> selectPlatformPage(Page<?> page,
                                           @Param("keyword") String keyword,
                                           @Param("status") Integer status,
                                           @Param("type") String type,
                                           @Param("level") String level,
                                           @Param("deployMode") String deployMode,
                                           @Param("categoryId") String categoryId,
                                           @Param("ownerDeptId") String ownerDeptId,
                                           @Param("isRecommend") Integer isRecommend,
                                           @Param("isHot") Integer isHot);

    /**
     * 根据ID查询平台详情
     */
    OaPlatformPO selectPlatformDetailById(@Param("id") String id);

    /**
     * 生成平台流水号
     */
    String selectPlatformSerialNo();

    /**
     * 更新平台状态
     */
    int updatePlatformStatus(@Param("id") String id, @Param("status") Integer status);

    /**
     * 逻辑删除平台
     */
    int deletePlatformByLogic(@Param("id") String id);

    /**
     * 增加浏览次数
     */
    int incrementViewCount(@Param("id") String id);

    /**
     * 增加使用次数
     */
    int incrementUseCount(@Param("id") String id);

    /**
     * 更新在线人数
     */
    int updateOnlineCount(@Param("id") String id, @Param("onlineCount") Integer onlineCount);

    /**
     * 查询推荐平台列表
     */
    List<OaPlatformPO> selectRecommendPlatforms(@Param("limit") int limit);

    /**
     * 查询热门平台列表
     */
    List<OaPlatformPO> selectHotPlatforms(@Param("limit") int limit);

    /**
     * 统计平台数量
     */
    Map<String, Object> selectPlatformCountStat(@Param("categoryId") String categoryId,
                                                 @Param("ownerDeptId") String ownerDeptId);

    /**
     * 更新宕机时间
     */
    int updateDowntime(@Param("id") String id);

    /**
     * 记录宕机时间
     */
    int recordDowntime(@Param("id") String id);
}

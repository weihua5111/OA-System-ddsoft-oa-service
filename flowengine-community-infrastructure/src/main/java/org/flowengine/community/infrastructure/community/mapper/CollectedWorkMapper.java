package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CollectedWorkPO;

/**
 * 文集/作品集 Mapper
 * 对应表 oa_collected_work
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollectedWorkMapper extends BaseMapper<CollectedWorkPO> {

    /**
     * 分页查询作品列表（公开已审核）
     */
    IPage<CollectedWorkPO> selectWorkPublicPage(
            Page<?> page,
            @Param("keyword") String keyword,
            @Param("category") String category,
            @Param("userId") String userId,
            @Param("status") String status);

    /**
     * 分页查询我的作品
     */
    IPage<CollectedWorkPO> selectWorkMyPage(
            Page<?> page,
            @Param("userId") String userId,
            @Param("keyword") String keyword,
            @Param("status") String status);

    /**
     * 根据ID查询作品详情
     */
    CollectedWorkPO selectWorkDetailById(@Param("id") Long id);

    /**
     * 查询用户作品数量
     */
    int countByUserId(@Param("userId") String userId);

    /**
     * 增加阅读数
     */
    int incrementViewCount(@Param("id") Long id);

    /**
     * 增加收藏数
     */
    int incrementCollectCount(@Param("id") Long id);

    /**
     * 减少收藏数
     */
    int decrementCollectCount(@Param("id") Long id);

    /**
     * 逻辑删除作品
     */
    int deleteWork(@Param("id") Long id, @Param("userId") String userId);

    /**
     * 更新评分
     */
    int updateScoreAvg(@Param("id") Long id, @Param("scoreAvg") java.math.BigDecimal scoreAvg, @Param("scoreCount") int scoreCount);

    /**
     * 更新章节数
     */
    int updateChapterCount(@Param("id") Long id, @Param("chapterCount") int chapterCount);
}

package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.EbookPO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 电子书Mapper
 */
@Mapper
public interface EbookMapper extends BaseMapper<EbookPO> {

    /**
     * 分页查询电子书列表
     */
    List<Map<String, Object>> selectEbookList(
            @Param("keyword") String keyword,
            @Param("categoryId") String categoryId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 统计电子书数量
     */
    int selectEbookCount(
            @Param("keyword") String keyword,
            @Param("categoryId") String categoryId);

    /**
     * 获取电子书详情
     */
    Map<String, Object> selectEbookDetail(@Param("id") Long id);

    /**
     * 原子递增阅读数
     */
    int incrementReadCount(@Param("id") Long id);

    /**
     * 原子递增收藏数
     */
    int incrementFavoriteCount(@Param("id") Long id);

    /**
     * 原子递减收藏数
     */
    int decrementFavoriteCount(@Param("id") Long id);

    /**
     * 删除电子书（软删除）
     */
    int deleteEbook(
            @Param("id") Long id,
            @Param("updateBy") String updateBy,
            @Param("updateTime") LocalDateTime updateTime);

    /**
     * 更新电子书章节数
     */
    int updateChapterCount(@Param("id") Long id, @Param("count") int count);
}

package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.CollectedWorkChapterPO;

/**
 * 作品章节 Mapper
 * 对应表 oa_collected_work_chapter
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollectedWorkChapterMapper extends BaseMapper<CollectedWorkChapterPO> {

    /**
     * 查询作品的所有章节（排序）
     */
    IPage<CollectedWorkChapterPO> selectChapterList(
            Page<?> page,
            @Param("workId") Long workId,
            @Param("status") String status);

    /**
     * 查询章节详情
     */
    CollectedWorkChapterPO selectChapterById(@Param("id") Long id);

    /**
     * 查询章节数量
     */
    int countByWorkId(@Param("workId") Long workId);

    /**
     * 查询作品总字数
     */
    int sumWordCountByWorkId(@Param("workId") Long workId);

    /**
     * 增加阅读数
     */
    int incrementReadCount(@Param("id") Long id);

    /**
     * 增加点赞数
     */
    int incrementLikeCount(@Param("id") Long id);

    /**
     * 逻辑删除章节
     */
    int deleteChapter(@Param("id") Long id, @Param("userId") String userId);

    /**
     * 获取作品的最大排序号
     */
    int getMaxSortOrder(@Param("workId") Long workId);
}

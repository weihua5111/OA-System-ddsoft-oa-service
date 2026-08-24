package org.flowengine.admin.infrastructure.library.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.library.entity.EbookPO;

import java.util.List;

/**
 * 电子书 Mapper 接口
 *
 * @author 陈伟华
 */
@Mapper
public interface EbookMapper extends BaseMapper<EbookPO> {

    /**
     * 根据状态查询电子书列表
     */
    List<EbookPO> selectByStatus(@Param("status") String status);

    /**
     * 根据分类查询电子书列表
     */
    List<EbookPO> selectByCategory(@Param("category") String category);

    /**
     * 根据作者查询电子书列表
     */
    List<EbookPO> selectByAuthor(@Param("author") String author);

    /**
     * 查询已发布的电子书列表
     */
    List<EbookPO> selectPublishedList();

    /**
     * 查询免费电子书列表
     */
    List<EbookPO> selectFreeList();

    /**
     * 根据评分排序查询
     */
    List<EbookPO> selectOrderByScore();

    /**
     * 根据阅读量排序查询
     */
    List<EbookPO> selectOrderByReadCount();

    /**
     * 增量浏览次数
     */
    int incrementViewCount(@Param("id") Long id);

    /**
     * 增量阅读次数
     */
    int incrementReadCount(@Param("id") Long id);

    /**
     * 增量下载次数
     */
    int incrementDownloadCount(@Param("id") Long id);
}

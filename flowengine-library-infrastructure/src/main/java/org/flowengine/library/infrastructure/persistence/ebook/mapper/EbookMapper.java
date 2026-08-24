package org.flowengine.library.infrastructure.persistence.ebook.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.library.infrastructure.persistence.ebook.po.EbookPO;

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
     * 查询已发布的电子书列表
     */
    List<EbookPO> selectPublishedList();

    /**
     * 查询免费电子书列表
     */
    List<EbookPO> selectFreeList();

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
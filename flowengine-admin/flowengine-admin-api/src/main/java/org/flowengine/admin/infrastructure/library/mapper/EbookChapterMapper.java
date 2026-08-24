package org.flowengine.admin.infrastructure.library.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.library.entity.EbookChapterPO;

import java.util.List;

/**
 * 电子书章节 Mapper 接口
 *
 * @author 陈伟华
 */
@Mapper
public interface EbookChapterMapper extends BaseMapper<EbookChapterPO> {

    /**
     * 根据电子书ID查询章节列表
     */
    List<EbookChapterPO> selectByEbookId(@Param("ebookId") Long ebookId);

    /**
     * 根据父章节ID查询子章节列表
     */
    List<EbookChapterPO> selectByParentId(@Param("parentId") Long parentId);

    /**
     * 根据章节编号查询
     */
    EbookChapterPO selectByEbookIdAndChapterNo(@Param("ebookId") Long ebookId, @Param("chapterNo") Integer chapterNo);

    /**
     * 查询免费章节
     */
    List<EbookChapterPO> selectFreeChapters(@Param("ebookId") Long ebookId);

    /**
     * 增量阅读次数
     */
    int incrementViewCount(@Param("id") Long id);

    /**
     * 计算电子书的总字数
     */
    Long sumWordCountByEbookId(@Param("ebookId") Long ebookId);

    /**
     * 查询电子书章节数量
     */
    Integer countByEbookId(@Param("ebookId") Long ebookId);
}

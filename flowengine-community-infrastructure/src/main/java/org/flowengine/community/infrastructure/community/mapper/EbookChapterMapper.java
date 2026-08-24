package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.EbookChapterPO;

import java.util.List;
import java.util.Map;

/**
 * 电子书章节Mapper
 */
@Mapper
public interface EbookChapterMapper extends BaseMapper<EbookChapterPO> {

    /**
     * 获取章节列表
     */
    List<Map<String, Object>> selectChapterList(@Param("ebookId") Long ebookId);

    /**
     * 获取章节详情
     */
    Map<String, Object> selectChapterDetail(@Param("id") Long id);

    /**
     * 获取上一章节
     */
    Map<String, Object> selectPrevChapter(@Param("ebookId") Long ebookId, @Param("chapterNo") Integer chapterNo);

    /**
     * 获取下一章节
     */
    Map<String, Object> selectNextChapter(@Param("ebookId") Long ebookId, @Param("chapterNo") Integer chapterNo);

    /**
     * 获取章节数量
     */
    int countByEbookId(@Param("ebookId") Long ebookId);

    /**
     * 获取最大章节序号
     */
    int getMaxChapterOrder(@Param("ebookId") Long ebookId);
}

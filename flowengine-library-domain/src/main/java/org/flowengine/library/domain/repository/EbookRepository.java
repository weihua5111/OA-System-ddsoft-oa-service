package org.flowengine.library.domain.repository;

import org.flowengine.library.domain.model.library.aggregate.Ebook;
import org.flowengine.library.domain.model.library.aggregate.EbookChapter;

import java.util.List;

/**
 * 电子书领域仓储接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface EbookRepository {

    // ==================== 电子书 ====================

    List<Ebook> findEbooksPage(String name, String code, String categoryId, String author, Integer status, String tags, int pageNo, int pageSize);

    long countEbooks(String name, String code, String categoryId, String author, Integer status, String tags);

    Ebook findEbookById(String id);

    Ebook saveEbook(Ebook ebook);

    void updateEbook(Ebook ebook);

    void deleteEbook(String id);

    void incrementEbookReadCount(String id);

    // ==================== 章节 ====================

    List<EbookChapter> findChaptersByEbookId(Long ebookId);

    EbookChapter findChapterById(Long id);

    long countChaptersByEbookId(Long ebookId);

    Long sumWordCountByEbookId(Long ebookId);

    EbookChapter saveChapter(EbookChapter chapter);

    void deleteChapter(Long id);
}

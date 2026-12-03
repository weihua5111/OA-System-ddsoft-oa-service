package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.Ebook;
import org.flowengine.community.domain.model.community.aggregate.EbookChapter;
import org.flowengine.community.domain.model.community.aggregate.EbookFavorite;
import org.flowengine.community.domain.model.community.aggregate.EbookShelf;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityEbookRepository（domain 端口）。 */
public interface CommunityEbookRepository {

    List<Map<String, Object>> selectEbookList(String keyword, String categoryId, int offset, int limit);
    int selectEbookCount(String keyword, String categoryId);
    Map<String, Object> selectEbookDetail(Long id);
    int incrementReadCount(Long id);
    int incrementFavoriteCount(Long id);
    int decrementFavoriteCount(Long id);
    int deleteEbook(Long id, String updateBy, LocalDateTime updateTime);
    int updateChapterCount(Long id, int count);
    List<Map<String, Object>> selectChapterList(Long ebookId);
    Map<String, Object> selectChapterDetail(Long id);
    Map<String, Object> selectPrevChapter(Long ebookId, Integer chapterNo);
    Map<String, Object> selectNextChapter(Long ebookId, Integer chapterNo);
    int countByEbookId(Long ebookId);
    int getMaxChapterOrder(Long ebookId);
    List<Map<String, Object>> selectShelfByUserId(String userId);
    int checkExists(Long ebookId, String userId);
    int checkFavoriteExists(Long ebookId, String userId);
    int updateReadProgress(Long ebookId, String userId, Long chapterId, Integer progress, LocalDateTime updateTime);
    List<Map<String, Object>> selectFavoritesByUserId(String userId);

    // ===== 实体级通用持久化能力（由 infrastructure 适配器实现） =====
    int insertShelf(EbookShelf entity);
    int deleteShelfById(Long id);
    int insertFavorite(EbookFavorite entity);
    int deleteFavoriteById(Long id);
    int insertEbook(Ebook entity);
    Ebook selectEbookById(Long id);
    int updateEbookById(Ebook entity);
    int insertEbookChapter(EbookChapter entity);
    EbookChapter selectEbookChapterById(Long id);
    int updateEbookChapterById(EbookChapter entity);
}

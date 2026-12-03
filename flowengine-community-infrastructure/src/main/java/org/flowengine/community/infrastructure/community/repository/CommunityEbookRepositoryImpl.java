package org.flowengine.community.infrastructure.community.repository;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.CommunityEbookRepository;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import org.flowengine.community.domain.model.community.aggregate.Ebook;
import org.flowengine.community.domain.model.community.aggregate.EbookChapter;
import org.flowengine.community.domain.model.community.aggregate.EbookFavorite;
import org.flowengine.community.domain.model.community.aggregate.EbookShelf;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityEbookRepository 的 infrastructure 实现。 */
@Repository
@RequiredArgsConstructor
public class CommunityEbookRepositoryImpl implements CommunityEbookRepository {

    private final org.flowengine.community.infrastructure.community.mapper.EbookMapper ebookMapper;
    private final org.flowengine.community.infrastructure.community.mapper.EbookChapterMapper ebookChapterMapper;
    private final org.flowengine.community.infrastructure.community.mapper.EbookShelfMapper ebookShelfMapper;
    private final org.flowengine.community.infrastructure.community.mapper.EbookFavoriteMapper ebookFavoriteMapper;

    @Override
    public List<Map<String, Object>> selectEbookList(String keyword, String categoryId, int offset, int limit) {
        return ebookMapper.selectEbookList(keyword, categoryId, offset, limit);
    }

    @Override
    public int selectEbookCount(String keyword, String categoryId) {
        return ebookMapper.selectEbookCount(keyword, categoryId);
    }

    @Override
    public Map<String, Object> selectEbookDetail(Long id) {
        return ebookMapper.selectEbookDetail(id);
    }

    @Override
    public int incrementReadCount(Long id) {
        return ebookMapper.incrementReadCount(id);
    }

    @Override
    public int incrementFavoriteCount(Long id) {
        return ebookMapper.incrementFavoriteCount(id);
    }

    @Override
    public int decrementFavoriteCount(Long id) {
        return ebookMapper.decrementFavoriteCount(id);
    }

    @Override
    public int deleteEbook(Long id, String updateBy, LocalDateTime updateTime) {
        return ebookMapper.deleteEbook(id, updateBy, updateTime);
    }

    @Override
    public int updateChapterCount(Long id, int count) {
        return ebookMapper.updateChapterCount(id, count);
    }

    @Override
    public List<Map<String, Object>> selectChapterList(Long ebookId) {
        return ebookChapterMapper.selectChapterList(ebookId);
    }

    @Override
    public Map<String, Object> selectChapterDetail(Long id) {
        return ebookChapterMapper.selectChapterDetail(id);
    }

    @Override
    public Map<String, Object> selectPrevChapter(Long ebookId, Integer chapterNo) {
        return ebookChapterMapper.selectPrevChapter(ebookId, chapterNo);
    }

    @Override
    public Map<String, Object> selectNextChapter(Long ebookId, Integer chapterNo) {
        return ebookChapterMapper.selectNextChapter(ebookId, chapterNo);
    }

    @Override
    public int countByEbookId(Long ebookId) {
        return ebookChapterMapper.countByEbookId(ebookId);
    }

    @Override
    public int getMaxChapterOrder(Long ebookId) {
        return ebookChapterMapper.getMaxChapterOrder(ebookId);
    }

    @Override
    public List<Map<String, Object>> selectShelfByUserId(String userId) {
        return ebookShelfMapper.selectShelfByUserId(userId);
    }

    @Override
    public int checkExists(Long ebookId, String userId) {
        return ebookShelfMapper.checkExists(ebookId, userId);
    }

    @Override
    public int checkFavoriteExists(Long ebookId, String userId) {
        return ebookFavoriteMapper.checkExists(ebookId, userId);
    }

    @Override
    public int updateReadProgress(Long ebookId, String userId, Long chapterId, Integer progress, LocalDateTime updateTime) {
        return ebookShelfMapper.updateReadProgress(ebookId, userId, chapterId, progress, updateTime);
    }

    @Override
    public List<Map<String, Object>> selectFavoritesByUserId(String userId) {
        return ebookFavoriteMapper.selectFavoritesByUserId(userId);
    }

    // ===== 实体级通用持久化能力实现 =====
    @Override
    public int insertShelf(EbookShelf entity) {
        return ebookShelfMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.EbookShelfPO.class));
    }

    @Override
    public int deleteShelfById(Long id) {
        return ebookShelfMapper.deleteById(id);
    }

    @Override
    public int insertFavorite(EbookFavorite entity) {
        return ebookFavoriteMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.EbookFavoritePO.class));
    }

    @Override
    public int deleteFavoriteById(Long id) {
        return ebookFavoriteMapper.deleteById(id);
    }

    @Override
    public int insertEbook(Ebook entity) {
        return ebookMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.EbookPO.class));
    }

    @Override
    public Ebook selectEbookById(Long id) {
        return BeanUtil.copyProperties(ebookMapper.selectById(id), Ebook.class);
    }

    @Override
    public int updateEbookById(Ebook entity) {
        return ebookMapper.updateById(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.EbookPO.class));
    }

    @Override
    public int insertEbookChapter(EbookChapter entity) {
        return ebookChapterMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.EbookChapterPO.class));
    }

    @Override
    public EbookChapter selectEbookChapterById(Long id) {
        return BeanUtil.copyProperties(ebookChapterMapper.selectById(id), EbookChapter.class);
    }

    @Override
    public int updateEbookChapterById(EbookChapter entity) {
        return ebookChapterMapper.updateById(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.EbookChapterPO.class));
    }

}

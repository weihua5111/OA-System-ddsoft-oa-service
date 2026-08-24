package org.flowengine.community.infrastructure.community.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.EbookRepository;
import org.flowengine.community.domain.model.community.aggregate.Ebook;
import org.flowengine.community.infrastructure.community.mapper.EbookMapper;
import org.flowengine.community.infrastructure.community.persistence.EbookPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 电子书仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class EbookRepositoryImpl implements EbookRepository {

    private final EbookMapper ebookMapper;

    @Override
    public Optional<Ebook> findById(Long id) {
        EbookPO po = ebookMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<Ebook> findList(String keyword, String categoryId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        return ebookMapper.selectEbookList(keyword, categoryId, offset, pageSize)
            .stream().map(this::mapToDomain).collect(Collectors.toList());
    }

    @Override
    public int count(String keyword, String categoryId) {
        return ebookMapper.selectEbookCount(keyword, categoryId);
    }

    @Override
    public Ebook save(Ebook ebook) {
        EbookPO po = toPO(ebook);
        if (ebook.getId() == null) {
            ebookMapper.insert(po);
        } else {
            ebookMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(Long id) {
        ebookMapper.deleteEbook(id, null, java.time.LocalDateTime.now());
    }

    @Override
    public void incrementReadCount(Long id) {
        ebookMapper.incrementReadCount(id);
    }

    @Override
    public void incrementFavoriteCount(Long id) {
        ebookMapper.incrementFavoriteCount(id);
    }

    @Override
    public void decrementFavoriteCount(Long id) {
        ebookMapper.decrementFavoriteCount(id);
    }

    private Ebook toDomain(EbookPO po) {
        Ebook ebook = new Ebook();
        ebook.setId(po.getId());
        ebook.setTitle(po.getTitle());
        ebook.setAuthor(po.getAuthor());
        ebook.setPublisher(po.getPublisher());
        ebook.setPublishDate(po.getPublishDate());
        ebook.setIsbn(po.getIsbn());
        ebook.setCoverUrl(po.getCoverUrl());
        ebook.setSummary(po.getSummary());
        ebook.setCategory(po.getCategory());
        ebook.setTags(po.getTags());
        ebook.setViewCount(po.getViewCount());
        ebook.setFavoriteCount(po.getFavoriteCount());
        ebook.setReadCount(po.getReadCount());
        ebook.setFileUrl(po.getFileUrl());
        ebook.setFileSize(po.getFileSize());
        ebook.setStatus(po.getStatus());
        ebook.setPublicFlag(po.getPublicFlag());
        ebook.setColumnId(po.getColumnId());
        ebook.setClassId(po.getClassId());
        ebook.setSubtitle(po.getSubtitle());
        ebook.setCoverImage(po.getCoverImage());
        ebook.setModuleId(po.getModuleId());
        ebook.setUserId(po.getUserId());
        ebook.setUserName(po.getUserName());
        ebook.setCreateBy(po.getCreateBy());
        ebook.setCreateTime(po.getCreateTime());
        ebook.setUpdateBy(po.getUpdateBy());
        ebook.setUpdateTime(po.getUpdateTime());
        ebook.setDelFlag(po.getDelFlag());
        return ebook;
    }

    private EbookPO toPO(Ebook ebook) {
        EbookPO po = new EbookPO();
        po.setId(ebook.getId());
        po.setTitle(ebook.getTitle());
        po.setAuthor(ebook.getAuthor());
        po.setPublisher(ebook.getPublisher());
        po.setPublishDate(ebook.getPublishDate());
        po.setIsbn(ebook.getIsbn());
        po.setCoverUrl(ebook.getCoverUrl());
        po.setSummary(ebook.getSummary());
        po.setCategory(ebook.getCategory());
        po.setTags(ebook.getTags());
        po.setViewCount(ebook.getViewCount());
        po.setFavoriteCount(ebook.getFavoriteCount());
        po.setReadCount(ebook.getReadCount());
        po.setFileUrl(ebook.getFileUrl());
        po.setFileSize(ebook.getFileSize());
        po.setStatus(ebook.getStatus());
        po.setPublicFlag(ebook.getPublicFlag());
        po.setColumnId(ebook.getColumnId());
        po.setClassId(ebook.getClassId());
        po.setSubtitle(ebook.getSubtitle());
        po.setCoverImage(ebook.getCoverImage());
        po.setModuleId(ebook.getModuleId());
        po.setUserId(ebook.getUserId());
        po.setUserName(ebook.getUserName());
        po.setCreateBy(ebook.getCreateBy());
        po.setCreateTime(ebook.getCreateTime());
        po.setUpdateBy(ebook.getUpdateBy());
        po.setUpdateTime(ebook.getUpdateTime());
        po.setDelFlag(ebook.getDelFlag());
        return po;
    }

    private Ebook mapToDomain(java.util.Map<String, Object> map) {
        Ebook ebook = new Ebook();
        ebook.setId(Long.valueOf(String.valueOf(map.get("id"))));
        ebook.setTitle(String.valueOf(map.get("title")));
        ebook.setAuthor(String.valueOf(map.get("author")));
        ebook.setSummary(String.valueOf(map.get("summary")));
        ebook.setCategory(String.valueOf(map.get("category")));
        return ebook;
    }
}

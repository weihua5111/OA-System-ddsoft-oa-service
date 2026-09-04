package org.flowengine.admin.application.library.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.flowengine.admin.application.library.service.IEbookService;
import org.flowengine.admin.domain.model.library.entity.EbookChapterPO;
import org.flowengine.admin.domain.model.library.entity.EbookPO;
import org.flowengine.admin.infrastructure.library.mapper.EbookChapterMapper;
import org.flowengine.admin.infrastructure.library.mapper.EbookMapper;
import org.flowengine.admin.web.library.dto.*;
import org.flowengine.admin.web.library.vo.EbookChapterVO;
import org.flowengine.admin.web.library.vo.EbookVO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 电子书服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EbookServiceImpl implements IEbookService {

    private final EbookMapper ebookMapper;
    private final EbookChapterMapper chapterMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(EbookCreateDTO dto) {
        EbookPO ebook = new EbookPO();
        ebook.setEbookName(dto.getEbookName());
        ebook.setEbookCode(generateEbookCode());
        ebook.setAuthor(dto.getAuthor());
        ebook.setTranslator(dto.getTranslator());
        ebook.setPublisher(dto.getPublisher());
        ebook.setPublishDate(dto.getPublishDate());
        ebook.setDescription(dto.getDescription());
        ebook.setCoverImage(dto.getCoverImage());
        ebook.setCategory(dto.getCategory());
        ebook.setTags(dto.getTags() != null ? String.join(",", dto.getTags()) : null);
        ebook.setSummary(dto.getSummary());
        ebook.setIsbn(dto.getIsbn());
        ebook.setFormat(dto.getFormat());
        ebook.setFileSize(dto.getFileSize());
        ebook.setFilePath(dto.getFilePath());
        ebook.setPrice(dto.getPrice());
        ebook.setOriginalPrice(dto.getOriginalPrice());
        ebook.setStatus(EbookPO.STATUS_DRAFT);
        ebook.setPublishStatus(0);
        ebook.setIsFree(dto.getPrice() != null && dto.getPrice().doubleValue() > 0 ? 0 : 1);
        ebook.setAccessLevel(dto.getAccessLevel() != null ? dto.getAccessLevel() : EbookPO.ACCESS_PUBLIC);
        ebook.setViewCount(0L);
        ebook.setReadCount(0L);
        ebook.setDownloadCount(0L);
        ebook.setScore(0.0);
        ebook.setScoreCount(0);
        ebook.setChapterCount(0);
        ebook.setWordCount(0L);
        ebook.setSort(dto.getSort() != null ? dto.getSort() : 0);
        ebook.setRemark(dto.getRemark());
        ebook.setCreateTime(LocalDateTime.now());
        ebook.setUpdateTime(LocalDateTime.now());
        ebook.setCreateBy(getLoginUserName());
        ebookMapper.insert(ebook);

        return ebook.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(EbookUpdateDTO dto) {
        EbookPO ebook = ebookMapper.selectById(dto.getId());
        if (ebook == null) {
            throw new ServiceException("电子书不存在");
        }

        if (StringUtils.isNotBlank(dto.getEbookName())) {
            ebook.setEbookName(dto.getEbookName());
        }
        if (dto.getAuthor() != null) {
            ebook.setAuthor(dto.getAuthor());
        }
        if (dto.getTranslator() != null) {
            ebook.setTranslator(dto.getTranslator());
        }
        if (dto.getPublisher() != null) {
            ebook.setPublisher(dto.getPublisher());
        }
        if (dto.getPublishDate() != null) {
            ebook.setPublishDate(dto.getPublishDate());
        }
        if (dto.getDescription() != null) {
            ebook.setDescription(dto.getDescription());
        }
        if (dto.getCoverImage() != null) {
            ebook.setCoverImage(dto.getCoverImage());
        }
        if (dto.getCategory() != null) {
            ebook.setCategory(dto.getCategory());
        }
        if (dto.getTags() != null) {
            ebook.setTags(String.join(",", dto.getTags()));
        }
        if (dto.getSummary() != null) {
            ebook.setSummary(dto.getSummary());
        }
        if (dto.getIsbn() != null) {
            ebook.setIsbn(dto.getIsbn());
        }
        if (dto.getFormat() != null) {
            ebook.setFormat(dto.getFormat());
        }
        if (dto.getFileSize() != null) {
            ebook.setFileSize(dto.getFileSize());
        }
        if (dto.getFilePath() != null) {
            ebook.setFilePath(dto.getFilePath());
        }
        if (dto.getPrice() != null) {
            ebook.setPrice(dto.getPrice());
            ebook.setIsFree(dto.getPrice().doubleValue() > 0 ? 0 : 1);
        }
        if (dto.getOriginalPrice() != null) {
            ebook.setOriginalPrice(dto.getOriginalPrice());
        }
        if (dto.getAccessLevel() != null) {
            ebook.setAccessLevel(dto.getAccessLevel());
        }
        if (dto.getSort() != null) {
            ebook.setSort(dto.getSort());
        }
        if (dto.getRemark() != null) {
            ebook.setRemark(dto.getRemark());
        }
        ebook.setUpdateTime(LocalDateTime.now());
        ebook.setUpdateBy(getLoginUserName());
        ebookMapper.updateById(ebook);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        EbookPO ebook = ebookMapper.selectById(id);
        if (ebook == null) {
            throw new ServiceException("电子书不存在");
        }

        LambdaQueryWrapper<EbookChapterPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookChapterPO::getEbookId, id);
        long chapterCount = chapterMapper.selectCount(wrapper);
        if (chapterCount > 0) {
            throw new ServiceException("该电子书存在章节，无法删除，请先删除所有章节");
        }

        ebookMapper.deleteById(id);
    }

    @Override
    public EbookVO getById(Long id) {
        EbookPO ebook = ebookMapper.selectById(id);
        if (ebook == null) {
            throw new ServiceException("电子书不存在");
        }

        Integer chapterCount = chapterMapper.countByEbookId(id);
        ebook.setChapterCount(chapterCount);

        Long wordCount = chapterMapper.sumWordCountByEbookId(id);
        ebook.setWordCount(wordCount != null ? wordCount : 0L);

        return EbookVO.fromPO(ebook);
    }

    @Override
    public Page<EbookVO> queryPage(EbookQueryDTO dto) {
        Page<EbookPO> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        LambdaQueryWrapper<EbookPO> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(StringUtils.isNotBlank(dto.getEbookCode()), EbookPO::getEbookCode, dto.getEbookCode())
               .like(StringUtils.isNotBlank(dto.getEbookName()), EbookPO::getEbookName, dto.getEbookName())
               .like(StringUtils.isNotBlank(dto.getAuthor()), EbookPO::getAuthor, dto.getAuthor())
               .eq(StringUtils.isNotBlank(dto.getCategory()), EbookPO::getCategory, dto.getCategory())
               .eq(StringUtils.isNotBlank(dto.getStatus()), EbookPO::getStatus, dto.getStatus())
               .eq(StringUtils.isNotBlank(dto.getAccessLevel()), EbookPO::getAccessLevel, dto.getAccessLevel())
               .eq(dto.getIsFree() != null, EbookPO::getIsFree, dto.getIsFree())
               .ge(dto.getStartTime() != null, EbookPO::getCreateTime,
                   dto.getStartTime() != null ? LocalDateTime.parse(dto.getStartTime() + " 00:00:00") : null)
               .le(dto.getEndTime() != null, EbookPO::getCreateTime,
                   dto.getEndTime() != null ? LocalDateTime.parse(dto.getEndTime() + " 23:59:59") : null)
               .orderByDesc(EbookPO::getCreateTime);

        Page<EbookPO> resultPage = ebookMapper.selectPage(page, wrapper);

        Page<EbookVO> voPage = new Page<>(resultPage.getCurrent(), resultPage.getSize(), resultPage.getTotal());
        voPage.setRecords(resultPage.getRecords().stream().map(EbookVO::fromPO).collect(Collectors.toList()));

        return voPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long id) {
        EbookPO ebook = ebookMapper.selectById(id);
        if (ebook == null) {
            throw new ServiceException("电子书不存在");
        }
        if (EbookPO.STATUS_PUBLISHED.equals(ebook.getStatus())) {
            throw new ServiceException("该电子书已发布");
        }

        ebook.setStatus(EbookPO.STATUS_PUBLISHED);
        ebook.setPublishStatus(1);
        ebook.setPublishTime(LocalDateTime.now());
        ebook.setUpdateTime(LocalDateTime.now());
        ebook.setUpdateBy(getLoginUserName());
        ebookMapper.updateById(ebook);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unpublish(Long id) {
        EbookPO ebook = ebookMapper.selectById(id);
        if (ebook == null) {
            throw new ServiceException("电子书不存在");
        }
        if (EbookPO.STATUS_OFFLINE.equals(ebook.getStatus())) {
            throw new ServiceException("该电子书已下架");
        }

        ebook.setStatus(EbookPO.STATUS_OFFLINE);
        ebook.setPublishStatus(0);
        ebook.setOfflineTime(LocalDateTime.now());
        ebook.setUpdateTime(LocalDateTime.now());
        ebook.setUpdateBy(getLoginUserName());
        ebookMapper.updateById(ebook);
    }

    @Override
    public EbookVO read(Long id) {
        EbookPO ebook = ebookMapper.selectById(id);
        if (ebook == null) {
            throw new ServiceException("电子书不存在");
        }

        Integer chapterCount = chapterMapper.countByEbookId(id);
        ebook.setChapterCount(chapterCount);

        Long wordCount = chapterMapper.sumWordCountByEbookId(id);
        ebook.setWordCount(wordCount != null ? wordCount : 0L);

        return EbookVO.fromPO(ebook);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addChapter(Long ebookId, ChapterCreateDTO dto) {
        EbookPO ebook = ebookMapper.selectById(ebookId);
        if (ebook == null) {
            throw new ServiceException("电子书不存在");
        }

        EbookChapterPO chapter = new EbookChapterPO();
        chapter.setEbookId(ebookId);
        chapter.setParentId(dto.getParentId() != null ? dto.getParentId() : 0L);
        chapter.setChapterTitle(dto.getChapterTitle());
        chapter.setChapterNo(dto.getChapterNo());
        chapter.setContent(dto.getContent());
        chapter.setSummary(dto.getSummary());
        chapter.setChapterType(dto.getChapterType() != null ? dto.getChapterType() : EbookChapterPO.TYPE_CHAPTER);
        chapter.setIsFreeRead(dto.getIsFreeRead() != null ? dto.getIsFreeRead() : 0);
        chapter.setIsVipChapter(dto.getIsVipChapter() != null ? dto.getIsVipChapter() : 0);
        chapter.setSort(dto.getSort() != null ? dto.getSort() : dto.getChapterNo());
        chapter.setWordCount(dto.getContent() != null ? dto.getContent().length() : 0);
        chapter.setViewCount(0L);
        chapter.setStatus(EbookChapterPO.STATUS_DRAFT);
        chapter.setRemark(dto.getRemark());
        chapter.setCreateTime(LocalDateTime.now());
        chapter.setUpdateTime(LocalDateTime.now());
        chapter.setCreateBy(getLoginUserName());
        chapterMapper.insert(chapter);

        updateEbookStatistics(ebookId);

        return chapter.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateChapter(ChapterUpdateDTO dto) {
        EbookChapterPO chapter = chapterMapper.selectById(dto.getId());
        if (chapter == null) {
            throw new ServiceException("章节不存在");
        }

        if (dto.getEbookId() != null) {
            chapter.setEbookId(dto.getEbookId());
        }
        if (dto.getParentId() != null) {
            chapter.setParentId(dto.getParentId());
        }
        if (StringUtils.isNotBlank(dto.getChapterTitle())) {
            chapter.setChapterTitle(dto.getChapterTitle());
        }
        if (dto.getChapterNo() != null) {
            chapter.setChapterNo(dto.getChapterNo());
        }
        if (dto.getContent() != null) {
            chapter.setContent(dto.getContent());
            chapter.setWordCount(dto.getContent().length());
        }
        if (dto.getSummary() != null) {
            chapter.setSummary(dto.getSummary());
        }
        if (dto.getChapterType() != null) {
            chapter.setChapterType(dto.getChapterType());
        }
        if (dto.getIsFreeRead() != null) {
            chapter.setIsFreeRead(dto.getIsFreeRead());
        }
        if (dto.getIsVipChapter() != null) {
            chapter.setIsVipChapter(dto.getIsVipChapter());
        }
        if (dto.getSort() != null) {
            chapter.setSort(dto.getSort());
        }
        if (dto.getRemark() != null) {
            chapter.setRemark(dto.getRemark());
        }
        chapter.setUpdateTime(LocalDateTime.now());
        chapter.setUpdateBy(getLoginUserName());
        chapterMapper.updateById(chapter);

        updateEbookStatistics(chapter.getEbookId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteChapter(Long id) {
        EbookChapterPO chapter = chapterMapper.selectById(id);
        if (chapter == null) {
            throw new ServiceException("章节不存在");
        }

        Long ebookId = chapter.getEbookId();

        LambdaQueryWrapper<EbookChapterPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookChapterPO::getParentId, id);
        long childCount = chapterMapper.selectCount(wrapper);
        if (childCount > 0) {
            throw new ServiceException("该章节存在子章节，无法删除，请先删除所有子章节");
        }

        chapterMapper.deleteById(id);

        updateEbookStatistics(ebookId);
    }

    @Override
    public List<EbookChapterVO> getChapters(Long ebookId) {
        LambdaQueryWrapper<EbookChapterPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookChapterPO::getEbookId, ebookId)
               .orderByAsc(EbookChapterPO::getSort)
               .orderByAsc(EbookChapterPO::getChapterNo);
        List<EbookChapterPO> chapterList = chapterMapper.selectList(wrapper);

        EbookPO ebook = ebookMapper.selectById(ebookId);
        final String ebookName = ebook != null ? ebook.getEbookName() : "";

        return buildChapterTree(chapterList, 0L, ebookName);
    }

    @Override
    public EbookChapterVO getChapterById(Long id) {
        EbookChapterPO chapter = chapterMapper.selectById(id);
        if (chapter == null) {
            throw new ServiceException("章节不存在");
        }

        EbookChapterVO vo = EbookChapterVO.fromPO(chapter);

        EbookPO ebook = ebookMapper.selectById(chapter.getEbookId());
        if (ebook != null) {
            vo.setEbookName(ebook.getEbookName());
        }

        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void score(Long id, ScoreDTO scoreDTO) {
        EbookPO ebook = ebookMapper.selectById(id);
        if (ebook == null) {
            throw new ServiceException("电子书不存在");
        }

        double totalScore = ebook.getScore() * ebook.getScoreCount() + scoreDTO.getScore();
        int newCount = ebook.getScoreCount() + 1;
        double newAvgScore = totalScore / newCount;

        ebook.setScore(Math.round(newAvgScore * 10) / 10.0);
        ebook.setScoreCount(newCount);
        ebook.setUpdateTime(LocalDateTime.now());
        ebookMapper.updateById(ebook);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementViewCount(Long id) {
        ebookMapper.incrementViewCount(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementReadCount(Long id) {
        ebookMapper.incrementReadCount(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementDownloadCount(Long id) {
        ebookMapper.incrementDownloadCount(id);
    }

    @Override
    public boolean checkCodeUnique(String ebookCode, Long excludeId) {
        LambdaQueryWrapper<EbookPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookPO::getEbookCode, ebookCode)
               .ne(excludeId != null, EbookPO::getId, excludeId);
        return ebookMapper.selectCount(wrapper) == 0;
    }

    private List<EbookChapterVO> buildChapterTree(List<EbookChapterPO> allList, Long parentId, String ebookName) {
        return allList.stream()
                .filter(chapter -> chapter.getParentId().equals(parentId))
                .map(chapter -> {
                    EbookChapterVO vo = EbookChapterVO.fromPO(chapter);
                    vo.setEbookName(ebookName);
                    vo.setChildren(buildChapterTree(allList, chapter.getId(), ebookName));
                    return vo;
                })
                .collect(Collectors.toList());
    }

    private void updateEbookStatistics(Long ebookId) {
        Integer chapterCount = chapterMapper.countByEbookId(ebookId);
        Long wordCount = chapterMapper.sumWordCountByEbookId(ebookId);

        EbookPO ebook = ebookMapper.selectById(ebookId);
        if (ebook != null) {
            ebook.setChapterCount(chapterCount);
            ebook.setWordCount(wordCount != null ? wordCount : 0L);
            ebook.setUpdateTime(LocalDateTime.now());
            ebookMapper.updateById(ebook);
        }
    }

    private String generateEbookCode() {
        return "EBK" + System.currentTimeMillis();
    }

    private String getLoginUserName() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
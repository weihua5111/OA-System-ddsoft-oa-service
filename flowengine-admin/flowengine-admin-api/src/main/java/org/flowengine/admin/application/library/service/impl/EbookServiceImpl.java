package org.flowengine.admin.application.library.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.flowengine.admin.application.library.service.IEbookService;
import org.flowengine.admin.domain.model.library.entity.EbookChapterPO;
import org.flowengine.admin.domain.model.library.entity.EbookPO;
import org.flowengine.admin.domain.model.library.repository.EbookChapterRepository;
import org.flowengine.admin.domain.model.library.repository.EbookRepository;
import org.flowengine.admin.web.library.dto.*;
import org.flowengine.admin.web.library.vo.EbookChapterVO;
import org.flowengine.admin.web.library.vo.EbookVO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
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

    private final EbookRepository ebookRepository;
    private final EbookChapterRepository chapterRepository;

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
        ebookRepository.save(ebook);

        return ebook.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(EbookUpdateDTO dto) {
        EbookPO ebook = ebookRepository.findById(dto.getId())
                .orElseThrow(() -> new ServiceException("电子书不存在"));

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
        ebookRepository.updateById(ebook);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        EbookPO ebook = ebookRepository.findById(id)
                .orElseThrow(() -> new ServiceException("电子书不存在"));

        Long chapterCount = chapterRepository.countByEbookId(id);
        if (chapterCount > 0) {
            throw new ServiceException("该电子书存在章节，无法删除，请先删除所有章节");
        }

        ebookRepository.deleteById(id);
    }

    @Override
    public EbookVO getById(Long id) {
        EbookPO ebook = ebookRepository.findById(id)
                .orElseThrow(() -> new ServiceException("电子书不存在"));

        Long chapterCount = chapterRepository.countByEbookId(id);
        ebook.setChapterCount(chapterCount.intValue());

        Long wordCount = chapterRepository.sumWordCountByEbookId(id);
        ebook.setWordCount(wordCount != null ? wordCount : 0L);

        return EbookVO.fromPO(ebook);
    }

    @Override
    public Page<EbookVO> queryPage(EbookQueryDTO dto) {
        Page<EbookPO> page = new Page<>(dto.getPageNum(), dto.getPageSize());

        LocalDateTime startTime = dto.getStartTime() != null ?
            LocalDateTime.parse(dto.getStartTime() + " 00:00:00") : null;
        LocalDateTime endTime = dto.getEndTime() != null ?
            LocalDateTime.parse(dto.getEndTime() + " 23:59:59") : null;

        Page<EbookPO> resultPage = (Page<EbookPO>) ebookRepository.queryPage(
            page, dto.getEbookCode(), dto.getEbookName(), dto.getAuthor(),
            dto.getCategory(), dto.getStatus(), dto.getAccessLevel(), dto.getIsFree(),
            startTime, endTime
        );

        Page<EbookVO> voPage = new Page<>(resultPage.getCurrent(), resultPage.getSize(), resultPage.getTotal());
        voPage.setRecords(resultPage.getRecords().stream().map(EbookVO::fromPO).collect(Collectors.toList()));

        return voPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long id) {
        EbookPO ebook = ebookRepository.findById(id)
                .orElseThrow(() -> new ServiceException("电子书不存在"));
        if (EbookPO.STATUS_PUBLISHED.equals(ebook.getStatus())) {
            throw new ServiceException("该电子书已发布");
        }

        ebook.setStatus(EbookPO.STATUS_PUBLISHED);
        ebook.setPublishStatus(1);
        ebook.setPublishTime(LocalDateTime.now());
        ebook.setUpdateTime(LocalDateTime.now());
        ebook.setUpdateBy(getLoginUserName());
        ebookRepository.updateById(ebook);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unpublish(Long id) {
        EbookPO ebook = ebookRepository.findById(id)
                .orElseThrow(() -> new ServiceException("电子书不存在"));
        if (EbookPO.STATUS_OFFLINE.equals(ebook.getStatus())) {
            throw new ServiceException("该电子书已下架");
        }

        ebook.setStatus(EbookPO.STATUS_OFFLINE);
        ebook.setPublishStatus(0);
        ebook.setOfflineTime(LocalDateTime.now());
        ebook.setUpdateTime(LocalDateTime.now());
        ebook.setUpdateBy(getLoginUserName());
        ebookRepository.updateById(ebook);
    }

    @Override
    public EbookVO read(Long id) {
        EbookPO ebook = ebookRepository.findById(id)
                .orElseThrow(() -> new ServiceException("电子书不存在"));

        Long chapterCount = chapterRepository.countByEbookId(id);
        ebook.setChapterCount(chapterCount.intValue());

        Long wordCount = chapterRepository.sumWordCountByEbookId(id);
        ebook.setWordCount(wordCount != null ? wordCount : 0L);

        return EbookVO.fromPO(ebook);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addChapter(Long ebookId, ChapterCreateDTO dto) {
        EbookPO ebook = ebookRepository.findById(ebookId)
                .orElseThrow(() -> new ServiceException("电子书不存在"));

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
        chapterRepository.save(chapter);

        updateEbookStatistics(ebookId);

        return chapter.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateChapter(ChapterUpdateDTO dto) {
        EbookChapterPO chapter = chapterRepository.findById(dto.getId())
                .orElseThrow(() -> new ServiceException("章节不存在"));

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
        chapterRepository.updateById(chapter);

        updateEbookStatistics(chapter.getEbookId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteChapter(Long id) {
        EbookChapterPO chapter = chapterRepository.findById(id)
                .orElseThrow(() -> new ServiceException("章节不存在"));

        Long ebookId = chapter.getEbookId();

        List<EbookChapterPO> childList = chapterRepository.findByParentId(id);
        if (childList != null && !childList.isEmpty()) {
            throw new ServiceException("该章节存在子章节，无法删除，请先删除所有子章节");
        }

        chapterRepository.deleteById(id);

        updateEbookStatistics(ebookId);
    }

    @Override
    public List<EbookChapterVO> getChapters(Long ebookId) {
        List<EbookChapterPO> chapterList = chapterRepository.findByEbookId(ebookId);
        if (chapterList == null) {
            chapterList = new ArrayList<>();
        }

        EbookPO ebook = ebookRepository.findById(ebookId).orElse(null);
        final String ebookName = ebook != null ? ebook.getEbookName() : "";

        return buildChapterTree(chapterList, 0L, ebookName);
    }

    @Override
    public EbookChapterVO getChapterById(Long id) {
        EbookChapterPO chapter = chapterRepository.findById(id)
                .orElseThrow(() -> new ServiceException("章节不存在"));

        EbookChapterVO vo = EbookChapterVO.fromPO(chapter);

        EbookPO ebook = ebookRepository.findById(chapter.getEbookId()).orElse(null);
        if (ebook != null) {
            vo.setEbookName(ebook.getEbookName());
        }

        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void score(Long id, ScoreDTO scoreDTO) {
        EbookPO ebook = ebookRepository.findById(id)
                .orElseThrow(() -> new ServiceException("电子书不存在"));

        double totalScore = ebook.getScore() * ebook.getScoreCount() + scoreDTO.getScore();
        int newCount = ebook.getScoreCount() + 1;
        double newAvgScore = totalScore / newCount;

        ebook.setScore(Math.round(newAvgScore * 10) / 10.0);
        ebook.setScoreCount(newCount);
        ebook.setUpdateTime(LocalDateTime.now());
        ebookRepository.updateById(ebook);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementViewCount(Long id) {
        ebookRepository.incrementViewCount(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementReadCount(Long id) {
        ebookRepository.incrementReadCount(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementDownloadCount(Long id) {
        ebookRepository.incrementDownloadCount(id);
    }

    @Override
    public boolean checkCodeUnique(String ebookCode, Long excludeId) {
        return ebookRepository.checkCodeUnique(ebookCode, excludeId);
    }

    private List<EbookChapterVO> buildChapterTree(List<EbookChapterPO> allList, Long parentId, String ebookName) {
        return allList.stream()
                .filter(chapter -> (parentId == null ? chapter.getParentId() == null : parentId.equals(chapter.getParentId())))
                .map(chapter -> {
                    EbookChapterVO vo = EbookChapterVO.fromPO(chapter);
                    vo.setEbookName(ebookName);
                    vo.setChildren(buildChapterTree(allList, chapter.getId(), ebookName));
                    return vo;
                })
                .collect(Collectors.toList());
    }

    private void updateEbookStatistics(Long ebookId) {
        Long chapterCount = chapterRepository.countByEbookId(ebookId);
        Long wordCount = chapterRepository.sumWordCountByEbookId(ebookId);

        EbookPO ebook = ebookRepository.findById(ebookId).orElse(null);
        if (ebook != null) {
            ebook.setChapterCount(chapterCount.intValue());
            ebook.setWordCount(wordCount != null ? wordCount : 0L);
            ebook.setUpdateTime(LocalDateTime.now());
            ebookRepository.updateById(ebook);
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
package org.flowengine.library.api.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.flowengine.library.api.application.dto.*;
import org.flowengine.library.infrastructure.persistence.ebook.mapper.EbookChapterMapper;
import org.flowengine.library.infrastructure.persistence.ebook.mapper.EbookMapper;
import org.flowengine.library.infrastructure.persistence.ebook.po.EbookChapterPO;
import org.flowengine.library.infrastructure.persistence.ebook.po.EbookPO;
import org.flowengine.library.infrastructure.persistence.library.mapper.FeLibCategoryMapper;
import org.flowengine.library.infrastructure.persistence.library.po.FeLibCategoryPO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 电子书应用服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EbookAppServiceImpl implements EbookAppService {

    private final EbookMapper ebookMapper;
    private final EbookChapterMapper chapterMapper;
    private final FeLibCategoryMapper categoryMapper;

    @Override
    public EbookListResp listEbooks(EbookQueryDTO query) {
        log.info("查询电子书列表: pageNo={}, pageSize={}", query.getPageNo(), query.getPageSize());

        Page<EbookPO> page = new Page<>(query.getPageNo(), query.getPageSize());
        LambdaQueryWrapper<EbookPO> wrapper = new LambdaQueryWrapper<>();

        wrapper.like(StringUtils.isNotBlank(query.getName()), EbookPO::getEbookName, query.getName())
               .eq(StringUtils.isNotBlank(query.getCode()), EbookPO::getEbookCode, query.getCode())
               .eq(StringUtils.isNotBlank(query.getCategoryId()), EbookPO::getCategory, query.getCategoryId())
               .like(StringUtils.isNotBlank(query.getAuthor()), EbookPO::getAuthor, query.getAuthor())
               .eq(query.getStatus() != null, EbookPO::getPublishStatus, query.getStatus())
               .like(StringUtils.isNotBlank(query.getTags()), EbookPO::getTags, query.getTags())
               .orderByDesc(EbookPO::getCreateTime);

        Page<EbookPO> resultPage = ebookMapper.selectPage(page, wrapper);

        EbookListResp resp = new EbookListResp();
        resp.setPageNo((int) resultPage.getCurrent());
        resp.setPageSize((int) resultPage.getSize());
        resp.setTotal(resultPage.getTotal());
        resp.setList(resultPage.getRecords().stream().map(this::convertToDetailDTO).collect(Collectors.toList()));

        return resp;
    }

    @Override
    public EbookDetailDTO getEbookDetail(String id) {
        log.info("获取电子书详情: id={}", id);

        EbookPO ebook = ebookMapper.selectById(id);
        if (ebook == null) {
            return null;
        }

        EbookDetailDTO detail = convertToDetailDTO(ebook);

        Integer chapterCount = chapterMapper.countByEbookId(Long.parseLong(id));
        detail.setChapterCount(chapterCount);

        Long wordCount = chapterMapper.sumWordCountByEbookId(Long.parseLong(id));
        detail.setWordCount(wordCount != null ? wordCount : 0L);

        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String createEbook(EbookCreateDTO dto, String username) {
        log.info("创建电子书: name={}, username={}", dto.getName(), username);

        EbookPO ebook = new EbookPO();
        ebook.setEbookName(dto.getName());
        ebook.setEbookCode(dto.getCode());
        ebook.setAuthor(dto.getAuthor());
        ebook.setPublisher(dto.getPublisher());
        ebook.setIsbn(dto.getIsbn());
        ebook.setDescription(dto.getDescription());
        ebook.setCoverImage(dto.getCoverImage());
        ebook.setCategory(dto.getCategoryId());
        ebook.setTags(dto.getTags() != null ? String.join(",", dto.getTags()) : null);
        ebook.setFilePath(dto.getFilePath());
        ebook.setFileSize(dto.getFileSize());
        ebook.setFormat(dto.getFileType());
        ebook.setStatus(dto.getStatus() != null && dto.getStatus() == 1 ? EbookPO.STATUS_PUBLISHED : EbookPO.STATUS_DRAFT);
        ebook.setPublishStatus(dto.getStatus() != null ? dto.getStatus() : 0);
        ebook.setAccessLevel(convertPermissionType(dto.getPermissionType()));
        ebook.setViewCount(0L);
        ebook.setReadCount(0L);
        ebook.setDownloadCount(0L);
        ebook.setScore(0.0);
        ebook.setScoreCount(0);
        ebook.setChapterCount(0);
        ebook.setWordCount(0L);
        ebook.setSort(dto.getSort() != null ? dto.getSort() : 0);
        ebook.setRemark(dto.getRemarks());
        ebook.setCreateBy(username);
        ebook.setCreateTime(LocalDateTime.now());
        ebook.setUpdateBy(username);
        ebook.setUpdateTime(LocalDateTime.now());

        ebookMapper.insert(ebook);

        return ebook.getId().toString();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateEbook(String id, EbookCreateDTO dto) {
        log.info("更新电子书: id={}", id);

        EbookPO ebook = ebookMapper.selectById(id);
        if (ebook == null) {
            throw new ServiceException("电子书不存在");
        }

        if (StringUtils.isNotBlank(dto.getName())) {
            ebook.setEbookName(dto.getName());
        }
        if (StringUtils.isNotBlank(dto.getCode())) {
            ebook.setEbookCode(dto.getCode());
        }
        if (dto.getAuthor() != null) {
            ebook.setAuthor(dto.getAuthor());
        }
        if (dto.getPublisher() != null) {
            ebook.setPublisher(dto.getPublisher());
        }
        if (dto.getIsbn() != null) {
            ebook.setIsbn(dto.getIsbn());
        }
        if (dto.getDescription() != null) {
            ebook.setDescription(dto.getDescription());
        }
        if (dto.getCoverImage() != null) {
            ebook.setCoverImage(dto.getCoverImage());
        }
        if (dto.getCategoryId() != null) {
            ebook.setCategory(dto.getCategoryId());
        }
        if (dto.getTags() != null) {
            ebook.setTags(String.join(",", dto.getTags()));
        }
        if (dto.getFilePath() != null) {
            ebook.setFilePath(dto.getFilePath());
        }
        if (dto.getFileSize() != null) {
            ebook.setFileSize(dto.getFileSize());
        }
        if (dto.getFileType() != null) {
            ebook.setFormat(dto.getFileType());
        }
        if (dto.getSort() != null) {
            ebook.setSort(dto.getSort());
        }
        if (dto.getRemarks() != null) {
            ebook.setRemark(dto.getRemarks());
        }

        ebook.setUpdateTime(LocalDateTime.now());
        ebookMapper.updateById(ebook);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteEbook(String id) {
        log.info("删除电子书: id={}", id);

        EbookPO ebook = ebookMapper.selectById(id);
        if (ebook == null) {
            throw new ServiceException("电子书不存在");
        }

        LambdaQueryWrapper<EbookChapterPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EbookChapterPO::getEbookId, Long.parseLong(id));
        long chapterCount = chapterMapper.selectCount(wrapper);
        if (chapterCount > 0) {
            throw new ServiceException("该电子书下存在章节，请先删除章节");
        }

        ebookMapper.deleteById(id);
    }

    @Override
    public EbookDetailDTO readEbook(String id) {
        log.info("阅读电子书: id={}", id);

        EbookDetailDTO detail = getEbookDetail(id);
        if (detail == null) {
            return null;
        }

        if (detail.getReadCount() != null) {
            detail.setReadCount(detail.getReadCount() + 1);
        } else {
            detail.setReadCount(1L);
        }

        ebookMapper.incrementReadCount(Long.parseLong(id));

        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publishEbook(String id) {
        log.info("发布电子书: id={}", id);

        EbookPO ebook = ebookMapper.selectById(id);
        if (ebook == null) {
            throw new ServiceException("电子书不存在");
        }
        if (EbookPO.STATUS_PUBLISHED.equals(ebook.getStatus())) {
            throw new ServiceException("电子书已发布");
        }

        ebook.setStatus(EbookPO.STATUS_PUBLISHED);
        ebook.setPublishStatus(1);
        ebook.setPublishTime(LocalDateTime.now());
        ebook.setUpdateTime(LocalDateTime.now());
        ebookMapper.updateById(ebook);
    }

    @Override
    public List<CategoryDetailDTO> listCategories(CategoryQueryDTO query) {
        log.info("查询电子书分类列表: type=2");

        List<FeLibCategoryPO> categoryList;

        if (query != null && query.getType() != null) {
            LambdaQueryWrapper<FeLibCategoryPO> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(FeLibCategoryPO::getType, query.getType())
                   .eq(query.getStatus() != null, FeLibCategoryPO::getStatus, query.getStatus())
                   .like(StringUtils.isNotBlank(query.getName()), FeLibCategoryPO::getName, query.getName())
                   .eq(StringUtils.isNotBlank(query.getCode()), FeLibCategoryPO::getCode, query.getCode())
                   .orderByAsc(FeLibCategoryPO::getSort);
            categoryList = categoryMapper.selectList(wrapper);
        } else {
            categoryList = categoryMapper.selectAllEnabledCategories(2);
        }

        return categoryList.stream().map(this::convertToCategoryDetailDTO).collect(Collectors.toList());
    }

    private EbookDetailDTO convertToDetailDTO(EbookPO ebook) {
        EbookDetailDTO dto = new EbookDetailDTO();
        dto.setId(ebook.getId() != null ? ebook.getId().toString() : null);
        dto.setName(ebook.getEbookName());
        dto.setCode(ebook.getEbookCode());
        dto.setCategoryId(ebook.getCategory());
        dto.setCoverImage(ebook.getCoverImage());
        dto.setAuthor(ebook.getAuthor());
        dto.setPublisher(ebook.getPublisher());
        dto.setIsbn(ebook.getIsbn());
        dto.setDescription(ebook.getDescription());
        dto.setSort(ebook.getSort());
        dto.setStatus(ebook.getPublishStatus());
        dto.setVisitCount(ebook.getViewCount());
        dto.setReadCount(ebook.getReadCount());
        dto.setFavoriteCount(0L);
        dto.setFilePath(ebook.getFilePath());
        dto.setFileSize(ebook.getFileSize());
        dto.setFileType(ebook.getFormat());
        dto.setChapterCount(ebook.getChapterCount());
        dto.setWordCount(ebook.getWordCount());
        dto.setPermissionType(convertAccessLevel(ebook.getAccessLevel()));
        dto.setVisibleDepts(null);
        dto.setVisibleUsers(null);
        dto.setTags(ebook.getTags());
        dto.setRemarks(ebook.getRemark());
        dto.setCreateBy(ebook.getCreateBy());
        dto.setCreateTime(ebook.getCreateTime());
        dto.setUpdateBy(ebook.getUpdateBy());
        dto.setUpdateTime(ebook.getUpdateTime());
        return dto;
    }

    private CategoryDetailDTO convertToCategoryDetailDTO(FeLibCategoryPO category) {
        CategoryDetailDTO dto = new CategoryDetailDTO();
        dto.setId(category.getId());
        dto.setName(category.getName());
        dto.setCode(category.getCode());
        dto.setParentId(category.getParentId());
        dto.setSort(category.getSort());
        dto.setType(category.getType());
        dto.setStatus(category.getStatus());
        dto.setRemarks(category.getRemarks());
        dto.setCreateBy(category.getCreateBy());
        dto.setCreateTime(category.getCreateTime());
        dto.setUpdateBy(category.getUpdateBy());
        dto.setUpdateTime(category.getUpdateTime());
        return dto;
    }

    private String convertPermissionType(Integer permissionType) {
        if (permissionType == null) {
            return EbookPO.ACCESS_PUBLIC;
        }
        return switch (permissionType) {
            case 2 -> EbookPO.ACCESS_PRIVATE;
            case 3 -> EbookPO.ACCESS_VIP;
            default -> EbookPO.ACCESS_PUBLIC;
        };
    }

    private Integer convertAccessLevel(String accessLevel) {
        if (StringUtils.isBlank(accessLevel)) {
            return 1;
        }
        return switch (accessLevel) {
            case EbookPO.ACCESS_PRIVATE -> 2;
            case EbookPO.ACCESS_VIP -> 3;
            default -> 1;
        };
    }
}

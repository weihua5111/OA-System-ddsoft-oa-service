package org.flowengine.admin.application.library.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.flowengine.admin.application.library.service.ILibraryDocumentService;
import org.flowengine.admin.application.library.service.ILibraryService;
import org.flowengine.admin.domain.model.library.entity.LibraryDocumentPO;
import org.flowengine.admin.domain.model.library.entity.LibraryPO;
import org.flowengine.admin.infrastructure.library.mapper.LibraryDocumentMapper;
import org.flowengine.admin.infrastructure.library.mapper.LibraryMapper;
import org.flowengine.admin.web.library.dto.LibraryDocumentCreateDTO;
import org.flowengine.admin.web.library.dto.LibraryDocumentQueryDTO;
import org.flowengine.admin.web.library.dto.LibraryDocumentUpdateDTO;
import org.flowengine.admin.web.library.vo.DocumentTreeVO;
import org.flowengine.admin.web.library.vo.LibraryDocumentVO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 文档管理服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LibraryDocumentServiceImpl implements ILibraryDocumentService {

    private final LibraryDocumentMapper documentMapper;
    private final LibraryMapper libraryMapper;
    private final ILibraryService libraryService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(LibraryDocumentCreateDTO dto) {
        LibraryPO library = libraryMapper.selectById(dto.getLibraryId());
        if (library == null) {
            throw new ServiceException("文库不存在");
        }

        LibraryDocumentPO document = new LibraryDocumentPO();
        document.setLibraryId(dto.getLibraryId());
        document.setParentId(dto.getParentId() != null ? dto.getParentId() : 0L);
        document.setTitle(dto.getTitle());
        document.setContent(dto.getContent());
        document.setSummary(dto.getSummary());
        document.setCoverImage(dto.getCoverImage());
        document.setDocumentType(dto.getDocumentType() != null ? dto.getDocumentType() : LibraryDocumentPO.TYPE_MARKDOWN);
        document.setExternalUrl(dto.getExternalUrl());
        document.setSort(dto.getSort() != null ? dto.getSort() : 0);
        document.setIsTop(dto.getIsTop() != null ? dto.getIsTop() : "0");
        document.setIsRecommend(dto.getIsRecommend() != null ? dto.getIsRecommend() : "0");
        document.setSeoTitle(dto.getSeoTitle());
        document.setSeoKeywords(dto.getSeoKeywords());
        document.setSeoDescription(dto.getSeoDescription());
        document.setStatus(LibraryDocumentPO.STATUS_DRAFT);
        document.setViewCount(0L);
        document.setLikeCount(0L);
        document.setRemark(dto.getRemark());
        document.setCreateTime(LocalDateTime.now());
        document.setUpdateTime(LocalDateTime.now());
        document.setCreateBy(getLoginUserName());
        documentMapper.insert(document);

        return document.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(LibraryDocumentUpdateDTO dto) {
        LibraryDocumentPO document = documentMapper.selectById(dto.getId());
        if (document == null) {
            throw new ServiceException("文档不存在");
        }

        if (dto.getLibraryId() != null) {
            document.setLibraryId(dto.getLibraryId());
        }
        if (dto.getParentId() != null) {
            document.setParentId(dto.getParentId());
        }
        if (StringUtils.isNotBlank(dto.getTitle())) {
            document.setTitle(dto.getTitle());
        }
        if (dto.getContent() != null) {
            document.setContent(dto.getContent());
        }
        if (dto.getSummary() != null) {
            document.setSummary(dto.getSummary());
        }
        if (dto.getCoverImage() != null) {
            document.setCoverImage(dto.getCoverImage());
        }
        if (dto.getDocumentType() != null) {
            document.setDocumentType(dto.getDocumentType());
        }
        if (dto.getExternalUrl() != null) {
            document.setExternalUrl(dto.getExternalUrl());
        }
        if (dto.getSort() != null) {
            document.setSort(dto.getSort());
        }
        if (dto.getIsTop() != null) {
            document.setIsTop(dto.getIsTop());
        }
        if (dto.getIsRecommend() != null) {
            document.setIsRecommend(dto.getIsRecommend());
        }
        if (dto.getSeoTitle() != null) {
            document.setSeoTitle(dto.getSeoTitle());
        }
        if (dto.getSeoKeywords() != null) {
            document.setSeoKeywords(dto.getSeoKeywords());
        }
        if (dto.getSeoDescription() != null) {
            document.setSeoDescription(dto.getSeoDescription());
        }
        if (dto.getRemark() != null) {
            document.setRemark(dto.getRemark());
        }
        document.setUpdateTime(LocalDateTime.now());
        document.setUpdateBy(getLoginUserName());
        documentMapper.updateById(document);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        LibraryDocumentPO document = documentMapper.selectById(id);
        if (document == null) {
            throw new ServiceException("文档不存在");
        }

        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryDocumentPO::getParentId, id);
        long childCount = documentMapper.selectCount(wrapper);
        if (childCount > 0) {
            throw new ServiceException("该文档存在子文档，无法删除，请先删除所有子文档");
        }

        documentMapper.deleteById(id);
    }

    @Override
    public LibraryDocumentVO getById(Long id) {
        LibraryDocumentPO document = documentMapper.selectById(id);
        if (document == null) {
            throw new ServiceException("文档不存在");
        }

        LibraryDocumentVO vo = LibraryDocumentVO.fromPO(document);

        LibraryPO library = libraryMapper.selectById(document.getLibraryId());
        if (library != null) {
            vo.setLibraryName(library.getLibraryName());
        }

        return vo;
    }

    @Override
    public Page<LibraryDocumentVO> queryPage(LibraryDocumentQueryDTO dto) {
        Page<LibraryDocumentPO> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(dto.getLibraryId() != null, LibraryDocumentPO::getLibraryId, dto.getLibraryId())
               .eq(dto.getParentId() != null, LibraryDocumentPO::getParentId, dto.getParentId())
               .eq(StringUtils.isNotBlank(dto.getDocumentType()), LibraryDocumentPO::getDocumentType, dto.getDocumentType())
               .eq(StringUtils.isNotBlank(dto.getStatus()), LibraryDocumentPO::getStatus, dto.getStatus())
               .eq(StringUtils.isNotBlank(dto.getIsTop()), LibraryDocumentPO::getIsTop, dto.getIsTop())
               .eq(StringUtils.isNotBlank(dto.getIsRecommend()), LibraryDocumentPO::getIsRecommend, dto.getIsRecommend())
               .like(StringUtils.isNotBlank(dto.getTitle()), LibraryDocumentPO::getTitle, dto.getTitle())
               .ge(dto.getStartTime() != null, LibraryDocumentPO::getCreateTime,
                   dto.getStartTime() != null ? LocalDateTime.parse(dto.getStartTime() + " 00:00:00") : null)
               .le(dto.getEndTime() != null, LibraryDocumentPO::getCreateTime,
                   dto.getEndTime() != null ? LocalDateTime.parse(dto.getEndTime() + " 23:59:59") : null)
               .orderByDesc(LibraryDocumentPO::getIsTop)
               .orderByAsc(LibraryDocumentPO::getSort)
               .orderByDesc(LibraryDocumentPO::getCreateTime);

        Page<LibraryDocumentPO> resultPage = documentMapper.selectPage(page, wrapper);

        Map<Long, String> libraryNameMap = new HashMap<>();
        List<LibraryDocumentVO> voList = resultPage.getRecords().stream().map(po -> {
            LibraryDocumentVO vo = LibraryDocumentVO.fromPO(po);
            if (!libraryNameMap.containsKey(po.getLibraryId())) {
                LibraryPO library = libraryMapper.selectById(po.getLibraryId());
                if (library != null) {
                    libraryNameMap.put(po.getLibraryId(), library.getLibraryName());
                }
            }
            vo.setLibraryName(libraryNameMap.get(po.getLibraryId()));
            return vo;
        }).collect(Collectors.toList());

        Page<LibraryDocumentVO> voPage = new Page<>(resultPage.getCurrent(), resultPage.getSize(), resultPage.getTotal());
        voPage.setRecords(voList);

        return voPage;
    }

    @Override
    public List<DocumentTreeVO> getTree(Long libraryId) {
        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryDocumentPO::getLibraryId, libraryId)
               .eq(LibraryDocumentPO::getStatus, LibraryDocumentPO.STATUS_PUBLISHED)
               .orderByAsc(LibraryDocumentPO::getSort)
               .orderByDesc(LibraryDocumentPO::getCreateTime);
        List<LibraryDocumentPO> documentList = documentMapper.selectList(wrapper);

        return buildTree(documentList, 0L);
    }

    private List<DocumentTreeVO> buildTree(List<LibraryDocumentPO> allList, Long parentId) {
        return allList.stream()
                .filter(doc -> doc.getParentId().equals(parentId))
                .map(doc -> {
                    DocumentTreeVO vo = new DocumentTreeVO();
                    vo.setId(doc.getId());
                    vo.setLibraryId(doc.getLibraryId());
                    vo.setParentId(doc.getParentId());
                    vo.setTitle(doc.getTitle());
                    vo.setDocumentType(doc.getDocumentType());
                    vo.setSort(doc.getSort());
                    vo.setStatus(doc.getStatus());
                    vo.setIsTop(doc.getIsTop());
                    vo.setChildren(buildTree(allList, doc.getId()));
                    return vo;
                })
                .collect(Collectors.toList());
    }

    @Override
    public LibraryDocumentVO preview(Long id) {
        LibraryDocumentPO document = documentMapper.selectById(id);
        if (document == null) {
            throw new ServiceException("文档不存在");
        }

        LibraryDocumentVO vo = LibraryDocumentVO.fromPO(document);

        LibraryPO library = libraryMapper.selectById(document.getLibraryId());
        if (library != null) {
            vo.setLibraryName(library.getLibraryName());
        }

        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementViewCount(Long id) {
        documentMapper.incrementViewCount(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementLikeCount(Long id) {
        documentMapper.incrementLikeCount(id);
    }

    @Override
    public List<LibraryDocumentVO> getTopDocuments(Long libraryId) {
        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryDocumentPO::getLibraryId, libraryId)
               .eq(LibraryDocumentPO::getIsTop, "1")
               .eq(LibraryDocumentPO::getStatus, LibraryDocumentPO.STATUS_PUBLISHED)
               .orderByAsc(LibraryDocumentPO::getSort);
        List<LibraryDocumentPO> documentList = documentMapper.selectList(wrapper);
        return documentList.stream().map(LibraryDocumentVO::fromPO).collect(Collectors.toList());
    }

    @Override
    public List<LibraryDocumentVO> getRecommendDocuments(Long libraryId) {
        LambdaQueryWrapper<LibraryDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LibraryDocumentPO::getLibraryId, libraryId)
               .eq(LibraryDocumentPO::getIsRecommend, "1")
               .eq(LibraryDocumentPO::getStatus, LibraryDocumentPO.STATUS_PUBLISHED)
               .orderByDesc(LibraryDocumentPO::getViewCount);
        List<LibraryDocumentPO> documentList = documentMapper.selectList(wrapper);
        return documentList.stream().map(LibraryDocumentVO::fromPO).collect(Collectors.toList());
    }

    private String getLoginUserName() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
package org.flowengine.admin.application.library.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.flowengine.admin.application.library.service.ILibraryService;
import org.flowengine.admin.domain.model.library.entity.LibraryPO;
import org.flowengine.admin.domain.model.library.repository.LibraryDocumentRepository;
import org.flowengine.admin.domain.model.library.repository.LibraryRepository;
import org.flowengine.admin.web.library.dto.*;
import org.flowengine.admin.web.library.vo.LibraryTreeVO;
import org.flowengine.admin.web.library.vo.LibraryVO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 文库服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LibraryServiceImpl implements ILibraryService {

    private final LibraryRepository libraryRepository;
    private final LibraryDocumentRepository documentRepository;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(LibraryCreateDTO dto) {
        LibraryPO library = new LibraryPO();
        library.setLibraryName(dto.getLibraryName());
        library.setLibraryCode(generateLibraryCode());
        library.setDescription(dto.getDescription());
        library.setCoverImage(dto.getCoverImage());
        library.setCategory(dto.getCategory());
        library.setTags(dto.getTags() != null ? String.join(",", dto.getTags()) : null);
        library.setSummary(dto.getSummary());
        library.setAllowExternal(dto.getAllowExternal());
        library.setAccessLevel(dto.getAccessLevel() != null ? dto.getAccessLevel() : LibraryPO.ACCESS_PUBLIC);
        library.setStatus(LibraryPO.STATUS_DRAFT);
        library.setPublishStatus(0);
        library.setViewCount(0L);
        library.setLikeCount(0L);
        library.setCollectCount(0L);
        library.setDocumentCount(0);
        library.setSort(dto.getSort() != null ? dto.getSort() : 0);
        library.setRemark(dto.getRemark());
        library.setCreateTime(LocalDateTime.now());
        library.setUpdateTime(LocalDateTime.now());
        library.setCreateBy(getLoginUserName());
        libraryRepository.save(library);

        return library.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(LibraryUpdateDTO dto) {
        LibraryPO library = libraryRepository.findById(dto.getId())
                .orElseThrow(() -> new ServiceException("文库不存在"));

        if (StringUtils.isNotBlank(dto.getLibraryName())) {
            library.setLibraryName(dto.getLibraryName());
        }
        if (dto.getDescription() != null) {
            library.setDescription(dto.getDescription());
        }
        if (dto.getCoverImage() != null) {
            library.setCoverImage(dto.getCoverImage());
        }
        if (dto.getCategory() != null) {
            library.setCategory(dto.getCategory());
        }
        if (dto.getTags() != null) {
            library.setTags(String.join(",", dto.getTags()));
        }
        if (dto.getSummary() != null) {
            library.setSummary(dto.getSummary());
        }
        if (dto.getAllowExternal() != null) {
            library.setAllowExternal(dto.getAllowExternal());
        }
        if (dto.getAccessLevel() != null) {
            library.setAccessLevel(dto.getAccessLevel());
        }
        if (dto.getSort() != null) {
            library.setSort(dto.getSort());
        }
        if (dto.getRemark() != null) {
            library.setRemark(dto.getRemark());
        }
        library.setUpdateTime(LocalDateTime.now());
        library.setUpdateBy(getLoginUserName());
        libraryRepository.updateById(library);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        LibraryPO library = libraryRepository.findById(id)
                .orElseThrow(() -> new ServiceException("文库不存在"));

        Long docCount = documentRepository.countByLibraryId(id);
        if (docCount > 0) {
            throw new ServiceException("该文库存在文档，无法删除，请先删除所有文档");
        }

        libraryRepository.deleteById(id);
    }

    @Override
    public LibraryVO getById(Long id) {
        LibraryPO library = libraryRepository.findById(id)
                .orElseThrow(() -> new ServiceException("文库不存在"));

        Long docCount = documentRepository.countByLibraryId(id);
        library.setDocumentCount(docCount.intValue());

        return LibraryVO.fromPO(library);
    }

    @Override
    public Page<LibraryVO> queryPage(LibraryQueryDTO dto) {
        Page<LibraryPO> page = new Page<>(dto.getPageNum(), dto.getPageSize());

        LocalDateTime startTime = dto.getStartTime() != null ? 
            LocalDateTime.parse(dto.getStartTime() + " 00:00:00") : null;
        LocalDateTime endTime = dto.getEndTime() != null ? 
            LocalDateTime.parse(dto.getEndTime() + " 23:59:59") : null;

        Page<LibraryPO> resultPage = (Page<LibraryPO>) libraryRepository.queryPage(
            page, dto.getLibraryCode(), dto.getLibraryName(), dto.getCategory(),
            dto.getStatus(), dto.getAccessLevel(), startTime, endTime
        );

        Page<LibraryVO> voPage = new Page<>(resultPage.getCurrent(), resultPage.getSize(), resultPage.getTotal());
        voPage.setRecords(resultPage.getRecords().stream().map(LibraryVO::fromPO).collect(Collectors.toList()));

        return voPage;
    }

    @Override
    public List<LibraryTreeVO> getTree() {
        List<LibraryPO> libraryList = libraryRepository.findAllPublished();

        return libraryList.stream().map(po -> {
            LibraryTreeVO vo = new LibraryTreeVO();
            vo.setId(po.getId());
            vo.setLibraryName(po.getLibraryName());
            vo.setLibraryCode(po.getLibraryCode());
            vo.setParentId(0L);
            vo.setSort(po.getSort());
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long id) {
        LibraryPO library = libraryRepository.findById(id)
                .orElseThrow(() -> new ServiceException("文库不存在"));
        if (LibraryPO.STATUS_PUBLISHED.equals(library.getStatus())) {
            throw new ServiceException("该文库已发布");
        }

        library.setStatus(LibraryPO.STATUS_PUBLISHED);
        library.setPublishStatus(1);
        library.setPublishTime(LocalDateTime.now());
        library.setUpdateTime(LocalDateTime.now());
        library.setUpdateBy(getLoginUserName());
        libraryRepository.updateById(library);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unpublish(Long id) {
        LibraryPO library = libraryRepository.findById(id)
                .orElseThrow(() -> new ServiceException("文库不存在"));
        if (LibraryPO.STATUS_OFFLINE.equals(library.getStatus())) {
            throw new ServiceException("该文库已下架");
        }

        library.setStatus(LibraryPO.STATUS_OFFLINE);
        library.setPublishStatus(0);
        library.setOfflineTime(LocalDateTime.now());
        library.setUpdateTime(LocalDateTime.now());
        library.setUpdateBy(getLoginUserName());
        libraryRepository.updateById(library);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementViewCount(Long id) {
        libraryRepository.incrementViewCount(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementLikeCount(Long id) {
        libraryRepository.incrementLikeCount(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementCollectCount(Long id) {
        libraryRepository.incrementCollectCount(id);
    }

    @Override
    public boolean checkCodeUnique(String libraryCode, Long excludeId) {
        return libraryRepository.checkCodeUnique(libraryCode, excludeId);
    }

    private String generateLibraryCode() {
        return "LIB" + System.currentTimeMillis();
    }

    private String getLoginUserName() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
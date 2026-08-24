package org.flowengine.library.api.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.library.api.application.dto.*;
import org.flowengine.library.infrastructure.persistence.library.mapper.FeLibCategoryMapper;
import org.flowengine.library.infrastructure.persistence.library.mapper.FeLibDocumentMapper;
import org.flowengine.library.infrastructure.persistence.library.mapper.FeLibLibraryMapper;
import org.flowengine.library.infrastructure.persistence.library.po.FeLibCategoryPO;
import org.flowengine.library.infrastructure.persistence.library.po.FeLibDocumentPO;
import org.flowengine.library.infrastructure.persistence.library.po.FeLibLibraryPO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 知识库应用服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LibraryAppServiceImpl implements LibraryAppService {

    private final FeLibLibraryMapper libraryMapper;
    private final FeLibDocumentMapper documentMapper;
    private final FeLibCategoryMapper categoryMapper;
    private final ObjectMapper objectMapper;

    // ==================== 知识库分类管理 ====================

    @Override
    public List<CategoryDetailDTO> listCategories(CategoryQueryDTO query) {
        log.info("查询分类列表: type={}, name={}", query.getType(), query.getName());

        List<FeLibCategoryPO> list = categoryMapper.selectCategoryList(
                query.getName(),
                query.getCode(),
                query.getParentId(),
                query.getType(),
                query.getStatus()
        );

        return list.stream().map(this::convertToCategoryDetail).collect(Collectors.toList());
    }

    @Override
    public CategoryDetailDTO getCategoryDetail(String id) {
        log.info("获取分类详情: id={}", id);

        FeLibCategoryPO po = categoryMapper.selectCategoryById(id);
        if (po == null) {
            return null;
        }
        return convertToCategoryDetail(po);
    }

    @Override
    @Transactional
    public String createCategory(CategoryCreateDTO dto, String username) {
        log.info("创建分类: name={}, username={}", dto.getName(), username);

        String id = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        FeLibCategoryPO po = new FeLibCategoryPO();
        po.setId(id);
        po.setName(dto.getName());
        po.setCode(dto.getCode());
        po.setParentId(dto.getParentId());
        po.setSort(dto.getSort());
        po.setType(dto.getType());
        po.setStatus(dto.getStatus());
        po.setRemarks(dto.getRemarks());
        po.setCreateBy(username);
        po.setCreateTime(now);

        categoryMapper.insertCategory(po);

        return id;
    }

    @Override
    @Transactional
    public void updateCategory(String id, CategoryCreateDTO dto) {
        log.info("更新分类: id={}", id);

        FeLibCategoryPO po = categoryMapper.selectCategoryById(id);
        if (po == null) {
            throw new ServiceException("分类不存在: " + id);
        }

        po.setName(dto.getName());
        po.setCode(dto.getCode());
        po.setParentId(dto.getParentId());
        po.setSort(dto.getSort());
        po.setType(dto.getType());
        po.setStatus(dto.getStatus());
        po.setRemarks(dto.getRemarks());
        po.setUpdateBy(dto.getCreateBy());
        po.setUpdateTime(LocalDateTime.now());

        categoryMapper.updateCategory(po);
    }

    @Override
    @Transactional
    public void deleteCategory(String id) {
        log.info("删除分类: id={}", id);
        categoryMapper.deleteCategory(id);
    }

    // ==================== 知识库管理 ====================

    @Override
    public LibraryListResp listLibraries(LibraryQueryDTO query) {
        log.info("查询知识库列表: pageNo={}, pageSize={}", query.getPageNo(), query.getPageSize());

        int offset = (query.getPageNo() - 1) * query.getPageSize();

        List<FeLibLibraryPO> list = libraryMapper.selectLibraryPage(
                query.getName(),
                query.getCode(),
                query.getCategoryId(),
                query.getStatus(),
                query.getPermissionType(),
                query.getPageSize(),
                offset
        );

        long total = libraryMapper.countLibrary(
                query.getName(),
                query.getCategoryId(),
                query.getStatus()
        );

        LibraryListResp resp = new LibraryListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());
        resp.setTotal(total);
        resp.setList(list.stream().map(this::convertToLibraryDetail).collect(Collectors.toList()));

        return resp;
    }

    @Override
    public LibraryDetailDTO getLibraryDetail(String id) {
        log.info("获取知识库详情: id={}", id);

        FeLibLibraryPO po = libraryMapper.selectLibraryById(id);
        if (po == null) {
            return null;
        }
        return convertToLibraryDetail(po);
    }

    @Override
    @Transactional
    public String createLibrary(LibraryCreateDTO dto, String username) {
        log.info("创建知识库: name={}, username={}", dto.getName(), username);

        String id = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        String categoryName = null;
        if (dto.getCategoryId() != null) {
            FeLibCategoryPO category = categoryMapper.selectCategoryById(dto.getCategoryId());
            if (category != null) {
                categoryName = category.getName();
            }
        }

        FeLibLibraryPO po = new FeLibLibraryPO();
        po.setId(id);
        po.setName(dto.getName());
        po.setCode(dto.getCode());
        po.setCategoryId(dto.getCategoryId());
        po.setCategoryName(categoryName);
        po.setCoverImage(dto.getCoverImage());
        po.setDescription(dto.getDescription());
        po.setSort(dto.getSort());
        po.setStatus(dto.getStatus());
        po.setVisitCount(0L);
        po.setFavoriteCount(0L);
        po.setDocumentCount(0L);
        po.setAllowComment(dto.getAllowComment());
        po.setAllowShare(dto.getAllowShare());
        po.setPermissionType(dto.getPermissionType());
        po.setVisibleDepts(convertToJson(dto.getVisibleDepts()));
        po.setVisibleUsers(convertToJson(dto.getVisibleUsers()));
        po.setTags(convertToJson(dto.getTags()));
        po.setRemarks(dto.getRemarks());
        po.setCreateBy(username);
        po.setCreateTime(now);

        libraryMapper.insertLibrary(po);

        return id;
    }

    @Override
    @Transactional
    public void updateLibrary(String id, LibraryCreateDTO dto) {
        log.info("更新知识库: id={}", id);

        FeLibLibraryPO po = libraryMapper.selectLibraryById(id);
        if (po == null) {
            throw new ServiceException("知识库不存在: " + id);
        }

        String categoryName = null;
        if (dto.getCategoryId() != null) {
            FeLibCategoryPO category = categoryMapper.selectCategoryById(dto.getCategoryId());
            if (category != null) {
                categoryName = category.getName();
            }
        }

        po.setName(dto.getName());
        po.setCode(dto.getCode());
        po.setCategoryId(dto.getCategoryId());
        po.setCategoryName(categoryName);
        po.setCoverImage(dto.getCoverImage());
        po.setDescription(dto.getDescription());
        po.setSort(dto.getSort());
        po.setStatus(dto.getStatus());
        po.setAllowComment(dto.getAllowComment());
        po.setAllowShare(dto.getAllowShare());
        po.setPermissionType(dto.getPermissionType());
        po.setVisibleDepts(convertToJson(dto.getVisibleDepts()));
        po.setVisibleUsers(convertToJson(dto.getVisibleUsers()));
        po.setTags(convertToJson(dto.getTags()));
        po.setRemarks(dto.getRemarks());
        po.setUpdateBy(dto.getCreateBy());
        po.setUpdateTime(LocalDateTime.now());

        libraryMapper.updateLibrary(po);
    }

    @Override
    @Transactional
    public void deleteLibrary(String id) {
        log.info("删除知识库: id={}", id);
        libraryMapper.deleteLibrary(id);
    }

    // ==================== 文档管理 ====================

    @Override
    public DocumentListResp listDocuments(DocumentQueryDTO query) {
        log.info("查询文档列表: pageNo={}, pageSize={}", query.getPageNo(), query.getPageSize());

        int offset = (query.getPageNo() - 1) * query.getPageSize();

        List<FeLibDocumentPO> list = documentMapper.selectDocumentPage(
                query.getTitle(),
                query.getLibraryId(),
                query.getCategoryId(),
                query.getParentId(),
                query.getDocType(),
                query.getStatus(),
                query.getPageSize(),
                offset
        );

        long total = documentMapper.countDocument(query.getLibraryId(), query.getStatus());

        DocumentListResp resp = new DocumentListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());
        resp.setTotal(total);
        resp.setList(list.stream().map(this::convertToDocumentDetail).collect(Collectors.toList()));

        return resp;
    }

    @Override
    public DocumentDetailDTO getDocumentDetail(String id) {
        log.info("获取文档详情: id={}", id);

        FeLibDocumentPO po = documentMapper.selectDocumentById(id);
        if (po == null) {
            return null;
        }
        return convertToDocumentDetail(po);
    }

    @Override
    @Transactional
    public String createDocument(DocumentCreateDTO dto, String username) {
        log.info("创建文档: title={}, username={}", dto.getTitle(), username);

        String id = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();

        String libraryName = null;
        if (dto.getLibraryId() != null) {
            FeLibLibraryPO library = libraryMapper.selectLibraryById(dto.getLibraryId());
            if (library != null) {
                libraryName = library.getName();
            }
        }

        FeLibDocumentPO po = new FeLibDocumentPO();
        po.setId(id);
        po.setTitle(dto.getTitle());
        po.setCode(dto.getCode() != null ? dto.getCode() : "DOC" + System.currentTimeMillis());
        po.setLibraryId(dto.getLibraryId());
        po.setCategoryId(dto.getCategoryId());
        po.setParentId(dto.getParentId());
        po.setDocType(dto.getDocType());
        po.setContent(dto.getContent());
        po.setSummary(dto.getSummary());
        po.setCoverImage(dto.getCoverImage());
        po.setSort(dto.getSort());
        po.setStatus(dto.getStatus());
        po.setVisitCount(0L);
        po.setLikeCount(0L);
        po.setCommentCount(0L);
        po.setVersion(1);
        po.setSource(dto.getSource());
        po.setAuthor(dto.getAuthor());
        po.setKeywords(dto.getKeywords());
        po.setTags(convertToJson(dto.getTags()));
        po.setRemarks(dto.getRemarks());
        po.setCreateBy(username);
        po.setCreateTime(now);

        documentMapper.insertDocument(po);

        updateLibraryDocumentCount(dto.getLibraryId());

        return id;
    }

    @Override
    @Transactional
    public void updateDocument(String id, DocumentCreateDTO dto) {
        log.info("更新文档: id={}", id);

        FeLibDocumentPO po = documentMapper.selectDocumentById(id);
        if (po == null) {
            throw new ServiceException("文档不存在: " + id);
        }

        po.setTitle(dto.getTitle());
        po.setCode(dto.getCode());
        po.setLibraryId(dto.getLibraryId());
        po.setCategoryId(dto.getCategoryId());
        po.setParentId(dto.getParentId());
        po.setDocType(dto.getDocType());
        po.setContent(dto.getContent());
        po.setSummary(dto.getSummary());
        po.setCoverImage(dto.getCoverImage());
        po.setSort(dto.getSort());
        po.setStatus(dto.getStatus());
        po.setSource(dto.getSource());
        po.setAuthor(dto.getAuthor());
        po.setKeywords(dto.getKeywords());
        po.setTags(convertToJson(dto.getTags()));
        po.setRemarks(dto.getRemarks());
        po.setVersion(po.getVersion() + 1);
        po.setUpdateBy(dto.getCreateBy());
        po.setUpdateTime(LocalDateTime.now());

        documentMapper.updateDocument(po);
    }

    @Override
    @Transactional
    public void deleteDocument(String id) {
        log.info("删除文档: id={}", id);

        FeLibDocumentPO po = documentMapper.selectDocumentById(id);
        if (po != null) {
            String libraryId = po.getLibraryId();
            documentMapper.deleteDocument(id);
            updateLibraryDocumentCount(libraryId);
        }
    }

    @Override
    public DocumentContentDTO getDocumentContent(String id) {
        log.info("获取文档内容: id={}", id);

        FeLibDocumentPO po = documentMapper.selectDocumentById(id);
        if (po == null) {
            return null;
        }

        DocumentContentDTO content = new DocumentContentDTO();
        content.setId(po.getId());
        content.setTitle(po.getTitle());
        content.setDocType(po.getDocType());
        content.setContent(po.getContent());
        content.setVersion(po.getVersion());
        content.setUpdateBy(po.getUpdateBy());
        content.setUpdateTime(po.getUpdateTime() != null ? po.getUpdateTime().toString() : null);

        documentMapper.incrementVisitCount(id);

        return content;
    }

    @Override
    @Transactional
    public void publishDocument(String id) {
        log.info("发布文档: id={}", id);
        documentMapper.publishDocument(id, "system");
    }

    // ==================== 私有方法 ====================

    private CategoryDetailDTO convertToCategoryDetail(FeLibCategoryPO po) {
        CategoryDetailDTO dto = new CategoryDetailDTO();
        dto.setId(po.getId());
        dto.setName(po.getName());
        dto.setCode(po.getCode());
        dto.setParentId(po.getParentId());
        dto.setSort(po.getSort());
        dto.setType(po.getType());
        dto.setStatus(po.getStatus());
        dto.setRemarks(po.getRemarks());
        dto.setCreateBy(po.getCreateBy());
        dto.setCreateTime(po.getCreateTime());
        dto.setUpdateBy(po.getUpdateBy());
        dto.setUpdateTime(po.getUpdateTime());

        if (po.getParentId() != null) {
            FeLibCategoryPO parent = categoryMapper.selectCategoryById(po.getParentId());
            if (parent != null) {
                dto.setParentName(parent.getName());
            }
        }

        return dto;
    }

    private LibraryDetailDTO convertToLibraryDetail(FeLibLibraryPO po) {
        LibraryDetailDTO dto = new LibraryDetailDTO();
        dto.setId(po.getId());
        dto.setName(po.getName());
        dto.setCode(po.getCode());
        dto.setCategoryId(po.getCategoryId());
        dto.setCategoryName(po.getCategoryName());
        dto.setCoverImage(po.getCoverImage());
        dto.setDescription(po.getDescription());
        dto.setSort(po.getSort());
        dto.setStatus(po.getStatus());
        dto.setVisitCount(po.getVisitCount());
        dto.setFavoriteCount(po.getFavoriteCount());
        dto.setDocumentCount(po.getDocumentCount());
        dto.setAllowComment(po.getAllowComment());
        dto.setAllowShare(po.getAllowShare());
        dto.setPermissionType(po.getPermissionType());
        dto.setVisibleDepts(po.getVisibleDepts());
        dto.setVisibleUsers(po.getVisibleUsers());
        dto.setTags(po.getTags());
        dto.setRemarks(po.getRemarks());
        dto.setCreateBy(po.getCreateBy());
        dto.setCreateTime(po.getCreateTime());
        dto.setUpdateBy(po.getUpdateBy());
        dto.setUpdateTime(po.getUpdateTime());
        return dto;
    }

    private DocumentDetailDTO convertToDocumentDetail(FeLibDocumentPO po) {
        DocumentDetailDTO dto = new DocumentDetailDTO();
        dto.setId(po.getId());
        dto.setTitle(po.getTitle());
        dto.setCode(po.getCode());
        dto.setLibraryId(po.getLibraryId());
        dto.setCategoryId(po.getCategoryId());
        dto.setParentId(po.getParentId());
        dto.setDocType(po.getDocType());
        dto.setSummary(po.getSummary());
        dto.setCoverImage(po.getCoverImage());
        dto.setSort(po.getSort());
        dto.setStatus(po.getStatus());
        dto.setVisitCount(po.getVisitCount());
        dto.setLikeCount(po.getLikeCount());
        dto.setCommentCount(po.getCommentCount());
        dto.setVersion(po.getVersion());
        dto.setSource(po.getSource());
        dto.setAuthor(po.getAuthor());
        dto.setKeywords(po.getKeywords());
        dto.setTags(po.getTags());
        dto.setAttachments(po.getAttachments());
        dto.setRemarks(po.getRemarks());
        dto.setCreateBy(po.getCreateBy());
        dto.setCreateTime(po.getCreateTime());
        dto.setUpdateBy(po.getUpdateBy());
        dto.setUpdateTime(po.getUpdateTime());

        if (po.getLibraryId() != null) {
            FeLibLibraryPO library = libraryMapper.selectLibraryById(po.getLibraryId());
            if (library != null) {
                dto.setLibraryName(library.getName());
            }
        }

        if (po.getParentId() != null) {
            FeLibDocumentPO parent = documentMapper.selectDocumentById(po.getParentId());
            if (parent != null) {
                dto.setParentTitle(parent.getTitle());
            }
        }

        return dto;
    }

    private void updateLibraryDocumentCount(String libraryId) {
        if (libraryId == null) {
            return;
        }
        long count = documentMapper.countDocument(libraryId, null);
        libraryMapper.updateDocumentCount(libraryId, count);
    }

    private String convertToJson(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.error("JSON转换失败", e);
            return null;
        }
    }
}

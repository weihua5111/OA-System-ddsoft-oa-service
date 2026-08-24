package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.FeFileLibraryDTO;
import org.flowengine.filemanager.application.filemanager.dto.FeFileLibraryQueryDTO;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 20260408-文件库管理服务
 * 提供文件库(文库)的CRUD操作
 *
 * @author weihua
 */
@Slf4j
@Service
public class FeFileLibraryManagerService {

    private final FeFileManagerMapper fileManagerMapper;

    public FeFileLibraryManagerService(FeFileManagerMapper fileManagerMapper) {
        this.fileManagerMapper = fileManagerMapper;
    }

    private static final String LIBRARY_FLAG_YES = "1";
    private static final String LIBRARY_FLAG_NO = "0";

    /**
     * 创建文库
     *
     * @param dto 文库信息
     * @param userId 创建者ID
     * @param userName 创建者名称
     * @return 新建文库ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createLibrary(FeFileLibraryDTO dto, String userId, String userName) {
        FeFileManagerPO library = new FeFileManagerPO();
        library.setFileName(dto.getLibraryName());
        library.setFileType("folder");
        library.setLibraryFlag(LIBRARY_FLAG_YES);
        library.setDescription(dto.getDescription());
        library.setCoverUrl(dto.getCoverUrl());
        library.setIcon(dto.getIcon());
        library.setColor(dto.getColor());
        library.setLibraryType(dto.getLibraryType());
        library.setIsPublic(dto.getIsPublic() != null ? dto.getIsPublic() : "0");
        library.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        library.setRecycleFlag("0");
        library.setDelFlag("0");
        library.setFileFloor(0);
        library.setVersionNum(1);
        library.setCreateBy(userId);
        library.setCreateTime(LocalDateTime.now());
        library.setUpdateBy(userId);
        library.setUpdateTime(LocalDateTime.now());
        library.setRemark(dto.getRemark());
        
        fileManagerMapper.insert(library);
        
        log.info("创建文库成功: id={}, name={}, userId={}", library.getId(), dto.getLibraryName(), userId);
        return library.getId();
    }

    /**
     * 更新文库
     *
     * @param libraryId 文库ID
     * @param dto 文库信息
     * @param userId 更新者ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateLibrary(Long libraryId, FeFileLibraryDTO dto, String userId) {
        FeFileManagerPO library = new FeFileManagerPO();
        library.setId(libraryId);
        library.setFileName(dto.getLibraryName());
        library.setDescription(dto.getDescription());
        library.setCoverUrl(dto.getCoverUrl());
        library.setIcon(dto.getIcon());
        library.setColor(dto.getColor());
        if (dto.getLibraryType() != null) {
            library.setLibraryType(dto.getLibraryType());
        }
        if (dto.getIsPublic() != null) {
            library.setIsPublic(dto.getIsPublic());
        }
        if (dto.getSortOrder() != null) {
            library.setSortOrder(dto.getSortOrder());
        }
        if (dto.getStatus() != null) {
            library.setStatus(dto.getStatus());
        }
        library.setUpdateBy(userId);
        library.setUpdateTime(LocalDateTime.now());
        library.setRemark(dto.getRemark());
        
        fileManagerMapper.updateById(library);
        
        log.info("更新文库成功: id={}, userId={}", libraryId, userId);
        return true;
    }

    /**
     * 删除文库(软删除)
     *
     * @param libraryId 文库ID
     * @param userId 操作者ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteLibrary(Long libraryId, String userId) {
        FeFileManagerPO library = new FeFileManagerPO();
        library.setId(libraryId);
        library.setDelFlag("1");
        library.setUpdateBy(userId);
        library.setUpdateTime(LocalDateTime.now());
        
        fileManagerMapper.updateById(library);
        
        log.info("删除文库成功: id={}, userId={}", libraryId, userId);
        return true;
    }

    /**
     * 根据ID获取文库详情
     *
     * @param libraryId 文库ID
     * @param userId 用户ID
     * @return 文库详情
     */
    public FeFileLibraryDTO getLibraryById(Long libraryId, String userId) {
        List<Map<String, Object>> libraries = fileManagerMapper.selectLibraryList(userId);
        if (libraries == null) {
            return null;
        }
        
        Map<String, Object> library = libraries.stream()
                .filter(l -> libraryId.equals(convertToLong(l.get("id"))))
                .findFirst()
                .orElse(null);
        
        if (library == null) {
            return null;
        }
        
        return convertToDTO(library);
    }

    /**
     * 分页查询文库列表
     *
     * @param query 查询条件
     * @param userId 用户ID
     * @return 分页结果
     */
    public Map<String, Object> queryLibraryPage(FeFileLibraryQueryDTO query, String userId) {
        List<Map<String, Object>> allLibraries = fileManagerMapper.selectLibraryList(userId);
        
        if (allLibraries == null) {
            allLibraries = new ArrayList<>();
        }
        
        // 条件过滤
        List<Map<String, Object>> filteredList = allLibraries.stream()
                .filter(lib -> {
                    if (query.getLibraryName() != null && !query.getLibraryName().isEmpty()) {
                        String name = String.valueOf(lib.get("file_name") != null ? lib.get("file_name") : "");
                        if (!name.toLowerCase().contains(query.getLibraryName().toLowerCase())) {
                            return false;
                        }
                    }
                    if (query.getLibraryType() != null && !query.getLibraryType().isEmpty()) {
                        String type = String.valueOf(lib.get("library_type") != null ? lib.get("library_type") : "");
                        if (!query.getLibraryType().equals(type)) {
                            return false;
                        }
                    }
                    if (query.getIsPublic() != null && !query.getIsPublic().isEmpty()) {
                        String isPublic = String.valueOf(lib.get("is_public") != null ? lib.get("is_public") : "");
                        if (!query.getIsPublic().equals(isPublic)) {
                            return false;
                        }
                    }
                    return true;
                })
                .collect(Collectors.toList());
        
        // 排序
        String orderBy = query.getOrderBy() != null ? query.getOrderBy() : "create_time";
        String sortDirection = query.getSortDirection() != null ? query.getSortDirection() : "desc";
        
        filteredList.sort((a, b) -> {
            Object valA = a.get(orderBy);
            Object valB = b.get(orderBy);
            if (valA == null && valB == null) return 0;
            if (valA == null) return sortDirection.equals("asc") ? 1 : -1;
            if (valB == null) return sortDirection.equals("asc") ? -1 : 1;
            int cmp = valA.toString().compareTo(valB.toString());
            return sortDirection.equals("asc") ? cmp : -cmp;
        });
        
        // 分页
        int total = filteredList.size();
        int pageNo = query.getPageNo();
        int pageSize = query.getPageSize();
        int start = (pageNo - 1) * pageSize;
        int end = Math.min(start + pageSize, total);
        
        List<Map<String, Object>> pagedList = start < total 
                ? filteredList.subList(start, end) 
                : new ArrayList<>();
        
        // 转换为DTO
        List<FeFileLibraryDTO> dtoList = pagedList.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
        
        Map<String, Object> result = new HashMap<>();
        result.put("rows", dtoList);
        result.put("total", total);
        result.put("pageNum", pageNo);
        result.put("pageSize", pageSize);
        result.put("pages", (total + pageSize - 1) / pageSize);
        
        return result;
    }

    /**
     * 获取用户所有文库
     *
     * @param userId 用户ID
     * @return 文库列表
     */
    public List<FeFileLibraryDTO> getAllLibraries(String userId) {
        List<Map<String, Object>> libraries = fileManagerMapper.selectLibraryList(userId);
        if (libraries == null) {
            return new ArrayList<>();
        }
        
        return libraries.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    /**
     * 转换Map到DTO
     */
    private FeFileLibraryDTO convertToDTO(Map<String, Object> map) {
        FeFileLibraryDTO dto = new FeFileLibraryDTO();
        dto.setId(convertToLong(map.get("id")));
        dto.setLibraryName(getStringValue(map, "file_name"));
        dto.setDescription(getStringValue(map, "description"));
        dto.setCoverUrl(getStringValue(map, "cover_url"));
        dto.setIcon(getStringValue(map, "icon"));
        dto.setColor(getStringValue(map, "color"));
        dto.setIsPublic(getStringValue(map, "is_public"));
        dto.setSortOrder(convertToInteger(map.get("sort_order")));
        dto.setLibraryType(getStringValue(map, "library_type"));
        dto.setFileCount(convertToLong(map.get("file_count")));
        dto.setTotalSize(convertToLong(map.get("total_size")));
        dto.setStatus(getStringValue(map, "status"));
        dto.setCreateBy(getStringValue(map, "create_by"));
        dto.setCreateTime(convertToLocalDateTime(map.get("create_time")));
        dto.setUpdateBy(getStringValue(map, "update_by"));
        dto.setUpdateTime(convertToLocalDateTime(map.get("update_time")));
        dto.setRemark(getStringValue(map, "remark"));
        return dto;
    }

    private Long convertToLong(Object value) {
        if (value == null) return null;
        if (value instanceof Long) return (Long) value;
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer convertToInteger(Object value) {
        if (value == null) return null;
        if (value instanceof Integer) return (Integer) value;
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String getStringValue(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value != null ? value.toString() : null;
    }

    private LocalDateTime convertToLocalDateTime(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDateTime) return (LocalDateTime) value;
        if (value instanceof java.sql.Timestamp) return ((java.sql.Timestamp) value).toLocalDateTime();
        try {
            return LocalDateTime.parse(value.toString());
        } catch (Exception e) {
            return null;
        }
    }
}

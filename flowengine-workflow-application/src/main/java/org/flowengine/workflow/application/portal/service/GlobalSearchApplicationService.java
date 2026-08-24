package org.flowengine.workflow.application.portal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.portal.dto.SearchHistoryDTO;
import org.flowengine.workflow.application.portal.dto.SearchFavoriteDTO;
import org.flowengine.workflow.application.portal.dto.SearchResultDTO;
import org.flowengine.workflow.infrastructure.portal.mapper.SearchHistoryMapper;
import org.flowengine.workflow.infrastructure.portal.mapper.SearchFavoriteMapper;
import org.flowengine.workflow.infrastructure.portal.persistence.SearchHistoryPO;
import org.flowengine.workflow.infrastructure.portal.persistence.SearchFavoritePO;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 全局搜索应用服务
 */
@Service
@RequiredArgsConstructor
public class GlobalSearchApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(GlobalSearchApplicationService.class);

    private final SearchHistoryMapper historyMapper;
    private final SearchFavoriteMapper favoriteMapper;
    private final ProcInfoMapper procInfoMapper;
    private final InstInfoMapper instInfoMapper;

    // 默认保留历史记录数量
    private static final int DEFAULT_HISTORY_LIMIT = 50;
    private static final int MAX_HISTORY_KEEP = 200;
    private static final int DEFAULT_RESULT_LIMIT = 20;
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 全局搜索
     */
    public SearchResultDTO globalSearch(String keyword, String searchType, String userId) {
        log.info("全局搜索: keyword={}, searchType={}, userId={}", keyword, searchType, userId);
        long startTime = System.currentTimeMillis();

        SearchResultDTO result = buildSearchResult(keyword, searchType);

        // 记录搜索历史
        if (keyword != null && !keyword.isBlank() && userId != null) {
            recordSearchHistory(keyword, searchType, userId);
        }

        long costTime = System.currentTimeMillis() - startTime;
        return SearchResultDTO.builder()
            .keyword(keyword)
            .searchType(searchType)
            .totalCount(result.getTotalCount())
            .workflows(result.getWorkflows())
            .documents(result.getDocuments())
            .others(result.getOthers())
            .costTime(costTime)
            .build();
    }

    /**
     * 获取用户搜索历史（去重关键词）
     */
    public List<SearchHistoryDTO> getSearchHistory(String userId, int limit) {
        log.info("获取搜索历史: userId={}, limit={}", userId, limit);
        int fetchLimit = (limit > 0 && limit <= DEFAULT_HISTORY_LIMIT) ? limit : DEFAULT_HISTORY_LIMIT;
        return historyMapper.selectDistinctByUserId(userId, fetchLimit).stream()
            .map(this::toHistoryDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取用户搜索收藏
     */
    public List<SearchFavoriteDTO> getSearchFavorites(String userId) {
        log.info("获取搜索收藏: userId={}", userId);
        return favoriteMapper.selectByUserId(userId).stream()
            .map(this::toFavoriteDTO)
            .collect(Collectors.toList());
    }

    /**
     * 收藏搜索关键词
     */
    @Transactional(rollbackFor = Exception.class)
    public Long favoriteKeyword(String userId, String keyword, String name, String searchType, String remark) {
        log.info("收藏关键词: userId={}, keyword={}, name={}", userId, keyword, name);

        // 检查是否已收藏
        if (favoriteMapper.countByUserIdAndKeyword(userId, keyword) > 0) {
            throw new IllegalArgumentException("该关键词已在收藏列表中");
        }

        SearchFavoritePO po = new SearchFavoritePO();
        po.setUserId(userId);
        po.setKeyword(keyword);
        po.setName(name != null && !name.isBlank() ? name : keyword);
        po.setSearchType(searchType != null ? searchType : "all");
        po.setRemark(remark);
        po.setSortOrder(0);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());
        favoriteMapper.insert(po);
        return po.getId();
    }

    /**
     * 取消收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public void unfavoriteKeyword(Long id, String userId) {
        log.info("取消收藏: id={}, userId={}", id, userId);
        int deleted = favoriteMapper.deleteByIdAndUserId(id, userId);
        if (deleted == 0) {
            throw new IllegalArgumentException("收藏记录不存在或无权操作");
        }
    }

    /**
     * 删除单条搜索历史
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteSearchHistory(String userId, String keyword) {
        log.info("删除搜索历史: userId={}, keyword={}", userId, keyword);
        historyMapper.deleteByUserIdAndKeyword(userId, keyword);
    }

    /**
     * 清空用户所有搜索历史
     */
    @Transactional(rollbackFor = Exception.class)
    public void clearSearchHistory(String userId) {
        log.info("清空搜索历史: userId={}", userId);
        historyMapper.deleteAllByUserId(userId);
    }

    /**
     * 清空用户所有收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public void clearSearchFavorites(String userId) {
        log.info("清空搜索收藏: userId={}", userId);
        favoriteMapper.deleteAllByUserId(userId);
    }

    // -------------------- 私有方法 --------------------

    /**
     * 构建搜索结果
     */
    private SearchResultDTO buildSearchResult(String keyword, String searchType) {
        if (keyword == null || keyword.isBlank()) {
            return SearchResultDTO.builder()
                .keyword("")
                .searchType(normalizeSearchType(searchType))
                .totalCount(0)
                .workflows(Collections.emptyList())
                .documents(Collections.emptyList())
                .others(Collections.emptyList())
                .costTime(0L)
                .build();
        }

        String normalizedKeyword = keyword.trim();
        String normalizedType = normalizeSearchType(searchType);
        List<SearchResultDTO.WorkflowSearchItem> workflows = searchWorkflows(normalizedKeyword, normalizedType);

        return SearchResultDTO.builder()
            .keyword(normalizedKeyword)
            .searchType(normalizedType)
            .totalCount(workflows.size())
            .workflows(workflows)
            .documents(Collections.emptyList())
            .others(Collections.emptyList())
            .costTime(0L)
            .build();
    }

    /**
     * 工作流检索实现：按流程定义名、流程定义Key、实例标题、实例单号联合检索。
     *
     * 兼容说明：j系统“全局搜索”优先返回工作流命中，这里改为数据库侧 LIKE 过滤，
     * 避免“先LIMIT再内存过滤”导致漏数，确保检索语义与j系统一致。
     */
    private List<SearchResultDTO.WorkflowSearchItem> searchWorkflows(String keyword, String searchType) {
        if (!"all".equals(searchType) && !"workflow".equals(searchType)) {
            return Collections.emptyList();
        }

        List<SearchResultDTO.WorkflowSearchItem> result = new ArrayList<>();

        LambdaQueryWrapper<ProcInfoPO> procWrapper = new LambdaQueryWrapper<ProcInfoPO>()
            .eq(ProcInfoPO::getDelFlag, 0)
            .and(w -> w.like(ProcInfoPO::getName, keyword).or().apply("\"key\" LIKE {0}", "%" + keyword + "%"))
            .orderByDesc(ProcInfoPO::getId)
            .last("LIMIT " + DEFAULT_RESULT_LIMIT);
        List<ProcInfoPO> procInfos = procInfoMapper.selectList(procWrapper);
        for (ProcInfoPO proc : procInfos) {
            result.add(new SearchResultDTO.WorkflowSearchItem(
                proc.getProcId(),
                safeText(proc.getName()),
                safeText(proc.getProcKey()),
                proc.getCateid() != null ? String.valueOf(proc.getCateid()) : "",
                mapProcStatus(proc.getStatus()),
                formatDateTime(proc.getCreatime()),
                formatDateTime(proc.getCreatime())
            ));
            if (result.size() >= DEFAULT_RESULT_LIMIT) {
                return result;
            }
        }

        int remain = DEFAULT_RESULT_LIMIT - result.size();
        if (remain <= 0) {
            return result;
        }

        LambdaQueryWrapper<InstInfoPO> instWrapper = new LambdaQueryWrapper<InstInfoPO>()
            .eq(InstInfoPO::getDelFlag, 0)
            .eq(InstInfoPO::getDeleteStatus, 0)
            .and(w -> w.like(InstInfoPO::getName, keyword)
                .or().like(InstInfoPO::getSn, keyword)
                .or().like(InstInfoPO::getProcKey, keyword))
            .orderByDesc(InstInfoPO::getCreateTime)
            .last("LIMIT " + remain);
        List<InstInfoPO> instInfos = instInfoMapper.selectList(instWrapper);
        for (InstInfoPO inst : instInfos) {
            result.add(new SearchResultDTO.WorkflowSearchItem(
                inst.getProcId(),
                safeText(inst.getName()),
                safeText(inst.getProcKey()),
                "",
                mapInstStatus(inst.getStatus()),
                formatDateTime(inst.getStartime()),
                formatDateTime(inst.getUpdateTime())
            ));
        }

        return result;
    }

    private String normalizeSearchType(String searchType) {
        if (searchType == null || searchType.isBlank()) {
            return "all";
        }
        String normalized = searchType.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "workflow", "document", "all" -> normalized;
            default -> "all";
        };
    }

    private boolean containsIgnoreCase(String source, String loweredKeyword) {
        return source != null && source.toLowerCase(Locale.ROOT).contains(loweredKeyword);
    }

    private String safeText(String value) {
        return value == null ? "" : value;
    }

    private String formatDateTime(LocalDateTime value) {
        return value == null ? "" : value.format(DATE_TIME_FORMATTER);
    }

    private String mapProcStatus(Integer status) {
        if (status == null) {
            return "UNKNOWN";
        }
        return status == 1 ? "ENABLED" : "DISABLED";
    }

    private String mapInstStatus(Integer status) {
        if (status == null) {
            return "UNKNOWN";
        }
        return switch (status) {
            case 1 -> "APPLY";
            case 2 -> "RUNNING";
            case 3 -> "FINISHED";
            case 9 -> "TERMINATED";
            default -> "UNKNOWN";
        };
    }

    /**
     * 记录搜索历史
     */
    private void recordSearchHistory(String keyword, String searchType, String userId) {
        try {
            // 如果关键词已存在，先删除旧记录再插入（更新搜索时间）
            if (historyMapper.countByUserIdAndKeyword(userId, keyword) > 0) {
                historyMapper.deleteByUserIdAndKeyword(userId, keyword);
            }

            SearchHistoryPO po = new SearchHistoryPO();
            po.setUserId(userId);
            po.setKeyword(keyword.trim());
            po.setSearchType(searchType != null ? searchType : "all");
            po.setSourceModule("global_search");
            po.setResultCount(0);
            po.setClickCount(0);
            po.setCreateTime(LocalDateTime.now());
            historyMapper.insert(po);

            // 清理过期历史
            historyMapper.deleteOldRecords(userId, MAX_HISTORY_KEEP);
        } catch (Exception e) {
            log.warn("记录搜索历史失败: {}", e.getMessage());
        }
    }

    /**
     * PO -> DTO 转换
     */
    private SearchHistoryDTO toHistoryDTO(SearchHistoryPO po) {
        return SearchHistoryDTO.builder()
            .id(po.getId())
            .userId(po.getUserId())
            .keyword(po.getKeyword())
            .searchType(po.getSearchType())
            .sourceModule(po.getSourceModule())
            .resultCount(po.getResultCount())
            .clickCount(po.getClickCount())
            .createTime(po.getCreateTime())
            .build();
    }

    /**
     * PO -> DTO 转换
     */
    private SearchFavoriteDTO toFavoriteDTO(SearchFavoritePO po) {
        return SearchFavoriteDTO.builder()
            .id(po.getId())
            .userId(po.getUserId())
            .keyword(po.getKeyword())
            .name(po.getName())
            .searchType(po.getSearchType())
            .filterParams(po.getFilterParams())
            .remark(po.getRemark())
            .sortOrder(po.getSortOrder())
            .createTime(po.getCreateTime())
            .updateTime(po.getUpdateTime())
            .build();
    }
}

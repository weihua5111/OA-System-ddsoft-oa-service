package org.flowengine.newscollect.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.newscollect.application.dto.*;
import org.flowengine.newscollect.domain.model.newscollect.entity.*;
import org.flowengine.newscollect.domain.service.NewsCollectDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Application service for news collect operations
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NewsCollectApplicationService {

    private final NewsCollectDomainService domainService;

    // ==================== NewsCollect operations ====================

    /**
     * Get paginated news collect list
     */
    @Transactional(readOnly = true)
    public List<NewsCollectDTO> getCollectPage(PageQueryDTO query) {
        log.info("Getting news collect page, query={}", query);
        List<NewsCollect> collects = domainService.getRootCollections();
        return collects.stream().map(this::toCollectDTO).toList();
    }

    /**
     * Create news collect
     */
    @Transactional
    public NewsCollectDTO createCollect(NewsCollectSaveDTO dto, Long userId) {
        log.info("Creating news collect, name={}, userId={}", dto.name(), userId);
        NewsCollect entity = domainService.createCollect(
            dto.name(), userId, dto.columnDictId(), dto.typeDictId()
        );
        return toCollectDTO(entity);
    }

    /**
     * Update news collect
     */
    @Transactional
    public NewsCollectDTO updateCollect(NewsCollectSaveDTO dto, Long userId) {
        log.info("Updating news collect, id={}", dto.id());
        NewsCollect entity = domainService.updateCollect(dto.id(), dto.name(), userId);
        return toCollectDTO(entity);
    }

    /**
     * Delete news collect
     */
    @Transactional
    public void deleteCollect(Long id, Long userId) {
        log.info("Deleting news collect, id={}, userId={}", id, userId);
        domainService.deleteCollect(id, userId);
    }

    /**
     * Toggle display status
     */
    @Transactional
    public NewsCollectDTO toggleDisplay(Long id, Long userId) {
        log.info("Toggling display, id={}, userId={}", id, userId);
        NewsCollect entity = domainService.toggleDisplay(id, userId);
        return toCollectDTO(entity);
    }

    /**
     * Change sort order with drag mode
     */
    @Transactional
    public void changeSort(ChangeSortDTO dto, Long userId) {
        log.info("Changing sort, dragNodeId={}, targetNodeId={}, mode={}, userId={}",
            dto.dragNodeId(), dto.targetNodeId(), dto.mode(), userId);
        domainService.changeSort(dto.dragNodeId(), dto.targetNodeId(), dto.mode(), userId);
    }

    // ==================== NewsCollectNode operations ====================

    /**
     * Create news collect node
     */
    @Transactional
    public NewsCollectNodeDTO createNode(NewsCollectNodeSaveDTO dto, Long userId) {
        log.info("Creating node, collectId={}, dirName={}", dto.newsCollectId(), dto.dirName());
        NewsCollectNode entity = domainService.createNode(
            dto.newsCollectId(),
            dto.parentId(),
            dto.dirName(),
            dto.contentType(),
            userId
        );
        return toNodeDTO(entity);
    }

    /**
     * Delete news collect node
     */
    @Transactional
    public void deleteNode(Long id, Long userId) {
        log.info("Deleting node, id={}, userId={}", id, userId);
        domainService.deleteNode(id, userId);
    }

    /**
     * Get tree structure for a collection
     */
    @Transactional(readOnly = true)
    public List<NewsCollectNodeDTO> getTree(Long collectId) {
        log.info("Getting tree structure, collectId={}", collectId);
        List<NewsCollectNode> nodes = domainService.getTreeStructure(collectId);
        return nodes.stream().map(this::toNodeDTO).toList();
    }

    // ==================== NewsSolution operations ====================

    /**
     * Get paginated solution list
     */
    @Transactional(readOnly = true)
    public List<NewsSolutionDTO> getSolutionPage(PageQueryDTO query) {
        log.info("Getting solution page, query={}", query);
        List<NewsSolution> solutions = domainService.getTopSolutions();
        return solutions.stream().map(this::toSolutionDTO).toList();
    }

    /**
     * Create news solution
     */
    @Transactional
    public NewsSolutionDTO createSolution(NewsSolutionSaveDTO dto, Long userId) {
        log.info("Creating solution, title={}", dto.title());
        NewsSolution entity = domainService.createSolution(dto.title(), dto.introduction(), userId);
        return toSolutionDTO(entity);
    }

    /**
     * Update news solution
     */
    @Transactional
    public NewsSolutionDTO updateSolution(NewsSolutionSaveDTO dto) {
        log.info("Updating solution, id={}", dto.id());
        NewsSolution entity = domainService.updateSolution(
            dto.id(), dto.title(), dto.introduction()
        );
        return toSolutionDTO(entity);
    }

    /**
     * Delete news solution
     */
    @Transactional
    public void deleteSolution(Long id) {
        log.info("Deleting solution, id={}", id);
        domainService.deleteSolution(id);
    }

    /**
     * Toggle top status
     */
    @Transactional
    public NewsSolutionDTO toggleTop(Long id) {
        log.info("Toggling top status, id={}", id);
        NewsSolution entity = domainService.toggleTop(id);
        return toSolutionDTO(entity);
    }

    // ==================== NewsSolutionTab operations ====================

    /**
     * Create solution tab
     */
    @Transactional
    public NewsSolutionTabDTO createTab(NewsSolutionTabSaveDTO dto) {
        log.info("Creating tab, solutionId={}, tabName={}", dto.newsSolutionId(), dto.tabName());
        NewsSolutionTab entity = domainService.createTab(
            dto.newsSolutionId(), dto.tabName(), dto.parentId()
        );
        return toTabDTO(entity);
    }

    /**
     * Delete solution tab
     */
    @Transactional
    public void deleteTab(Long id) {
        log.info("Deleting tab, id={}", id);
        domainService.deleteTab(id);
    }

    // ==================== NewsSolutionTheme operations ====================

    /**
     * Get paginated theme list
     */
    @Transactional(readOnly = true)
    public List<NewsSolutionThemeDTO> getThemePage(PageQueryDTO query) {
        log.info("Getting theme page, query={}", query);
        List<NewsSolutionTheme> themes = domainService.getAllThemes();
        return themes.stream().map(this::toThemeDTO).toList();
    }

    /**
     * Create theme
     */
    @Transactional
    public NewsSolutionThemeDTO createTheme(NewsSolutionThemeSaveDTO dto, Long userId) {
        log.info("Creating theme, title={}", dto.title());
        NewsSolutionTheme entity = domainService.createTheme(
            dto.title(), dto.introduction(), dto.banner(), dto.columnDictId(), userId
        );
        return toThemeDTO(entity);
    }

    /**
     * Update theme
     */
    @Transactional
    public NewsSolutionThemeDTO updateTheme(NewsSolutionThemeSaveDTO dto) {
        log.info("Updating theme, id={}", dto.id());
        NewsSolutionTheme entity = domainService.updateTheme(
            dto.id(), dto.title(), dto.introduction(), dto.banner()
        );
        return toThemeDTO(entity);
    }

    /**
     * Delete theme
     */
    @Transactional
    public void deleteTheme(Long id) {
        log.info("Deleting theme, id={}", id);
        domainService.deleteTheme(id);
    }

    // ==================== Converter methods ====================

    private NewsCollectDTO toCollectDTO(NewsCollect entity) {
        return new NewsCollectDTO(
            entity.getId(),
            entity.getName(),
            entity.getColumnDictId(),
            entity.getTypeDictId(),
            entity.getColumnDictName(),
            entity.getTypeDictName(),
            entity.getCoverImg(),
            entity.getSort(),
            entity.getTagDictId(),
            entity.getCreateBy(),
            entity.getCreateTime(),
            entity.getUpdateBy(),
            entity.getUpdateTime(),
            entity.getNameColour(),
            entity.getFontSize(),
            entity.getDisplay(),
            entity.getDescription()
        );
    }

    private NewsCollectNodeDTO toNodeDTO(NewsCollectNode entity) {
        return new NewsCollectNodeDTO(
            entity.getId(),
            entity.getParentId(),
            entity.getNewsCollectId(),
            entity.getSort(),
            entity.getDirName(),
            entity.getCreateTime(),
            entity.getUpdateTime(),
            entity.getContentType(),
            entity.getNewsId(),
            null
        );
    }

    private NewsSolutionDTO toSolutionDTO(NewsSolution entity) {
        return new NewsSolutionDTO(
            entity.getId(),
            entity.getTitle(),
            entity.getIsTop(),
            entity.getIsStat(),
            entity.getColumnDictId(),
            entity.getTypeDictId(),
            entity.getBackImg(),
            entity.getCoverImg(),
            entity.getTopImg(),
            entity.getIntroduction(),
            entity.getCreateTime(),
            entity.getUpdateTime()
        );
    }

    private NewsSolutionTabDTO toTabDTO(NewsSolutionTab entity) {
        return new NewsSolutionTabDTO(
            entity.getId(),
            entity.getTabName(),
            entity.getNewsList(),
            entity.getNewsCollects(),
            entity.getParentId(),
            entity.getNewsSolutionId(),
            entity.getSort()
        );
    }

    private NewsSolutionThemeDTO toThemeDTO(NewsSolutionTheme entity) {
        return new NewsSolutionThemeDTO(
            entity.getId(),
            entity.getTitle(),
            entity.getIntroduction(),
            entity.getBanner(),
            entity.getColumnDictId(),
            entity.getCreateTime(),
            entity.getUpdateTime()
        );
    }
}

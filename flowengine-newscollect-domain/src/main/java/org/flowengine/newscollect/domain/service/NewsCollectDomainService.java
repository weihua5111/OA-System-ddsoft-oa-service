package org.flowengine.newscollect.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.newscollect.domain.model.newscollect.entity.NewsCollect;
import org.flowengine.newscollect.domain.model.newscollect.entity.NewsCollectNode;
import org.flowengine.newscollect.domain.model.newscollect.entity.NewsSolution;
import org.flowengine.newscollect.domain.model.newscollect.entity.NewsSolutionTab;
import org.flowengine.newscollect.domain.model.newscollect.entity.NewsSolutionTheme;
import org.flowengine.newscollect.domain.model.newscollect.repository.*;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Domain service for news collect business logic
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NewsCollectDomainService {

    private final NewsCollectRepository newsCollectRepository;
    private final NewsCollectNodeRepository newsCollectNodeRepository;
    private final NewsSolutionRepository newsSolutionRepository;
    private final NewsSolutionTabRepository newsSolutionTabRepository;
    private final NewsSolutionThemeRepository newsSolutionThemeRepository;

    // ==================== NewsCollect operations ====================

    /**
     * Create a new news collect
     */
    public NewsCollect createCollect(String name, Long userId, String columnDictId, String typeDictId) {
        log.info("Creating news collect, name={}, userId={}", name, userId);
        NewsCollect collect = new NewsCollect();
        collect.setName(name);
        collect.setCreateBy(userId);
        collect.setCreateTime(LocalDateTime.now());
        collect.setUpdateBy(userId);
        collect.setUpdateTime(LocalDateTime.now());
        collect.setDeleteFlag(0);
        collect.setDisplay(NewsCollect.DISPLAY_SHOW);
        collect.setSort(0);
        collect.setColumnDictId(columnDictId);
        collect.setTypeDictId(typeDictId);
        return newsCollectRepository.save(collect);
    }

    /**
     * Update news collect
     */
    public NewsCollect updateCollect(Long id, String name, Long userId) {
        log.info("Updating news collect, id={}, name={}", id, name);
        NewsCollect collect = newsCollectRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("News collect not found, id=" + id));
        // 归属校验：仅创建人可修改（R2-G 中危 IDOR）
        requireCollectOwner(collect, userId, "无权修改他人收藏夹");
        collect.setName(name);
        collect.setUpdateBy(userId);
        collect.setUpdateTime(LocalDateTime.now());
        return newsCollectRepository.save(collect);
    }

    /**
     * Delete news collect (logical delete)
     */
    public void deleteCollect(Long id, Long userId) {
        log.info("Deleting news collect, id={}", id);
        NewsCollect collect = newsCollectRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("News collect not found, id=" + id));
        // 归属校验：仅创建人可删除（R2-G 中危 IDOR）
        requireCollectOwner(collect, userId, "无权删除他人收藏夹");
        newsCollectRepository.logicalDeleteById(id);
    }

    /**
     * Get all root collections
     */
    public List<NewsCollect> getRootCollections() {
        return newsCollectRepository.findAllRoot();
    }

    /**
     * Toggle display status
     */
    public NewsCollect toggleDisplay(Long id, Long userId) {
        NewsCollect collect = newsCollectRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("News collect not found, id=" + id));
        // 归属校验：仅创建人可切换显隐（R2-G 中危 IDOR）
        requireCollectOwner(collect, userId, "无权修改他人收藏夹显隐");
        if (collect.isVisible()) {
            collect.hide();
        } else {
            collect.show();
        }
        return newsCollectRepository.save(collect);
    }

    // ==================== NewsCollectNode operations ====================

    /**
     * Create a node in collection tree
     */
    public NewsCollectNode createNode(Long collectId, Long parentId, String dirName,
                                      Integer contentType, Long userId) {
        log.info("Creating node, collectId={}, parentId={}, dirName={}", collectId, parentId, dirName);
        NewsCollectNode node = new NewsCollectNode();
        node.setNewsCollectId(collectId);
        node.setParentId(parentId != null ? parentId : NewsCollectNode.ROOT_PARENT_ID);
        node.setDirName(dirName);
        node.setContentType(contentType != null ? contentType : NewsCollectNode.TYPE_DIRECTORY);
        node.setSort(0);
        node.setCreateTime(LocalDateTime.now());
        node.setUpdateTime(LocalDateTime.now());
        node.setDeleteFlag(0);
        return newsCollectNodeRepository.save(node);
    }

    /**
     * Get tree structure for a collection
     */
    public List<NewsCollectNode> getTreeStructure(Long collectId) {
        return newsCollectNodeRepository.findTreeByNewsCollectId(collectId);
    }

    /**
     * Delete node (logical delete)
     */
    public void deleteNode(Long nodeId, Long userId) {
        log.info("Deleting node, nodeId={}", nodeId);
        NewsCollectNode node = newsCollectNodeRepository.findById(nodeId)
                .orElseThrow(() -> new IllegalArgumentException("Node not found, id=" + nodeId));
        // 归属校验：仅所属收藏夹创建人可删除节点（R2-G 中危 IDOR）
        requireNodeOwner(node, userId, "无权删除他人收藏夹节点");
        newsCollectNodeRepository.logicalDeleteById(nodeId);
    }

    // ==================== Sort change operations ====================

    /**
     * Change sort with drag mode
     * @param dragNodeId The node being dragged
     * @param targetNodeId The target node
     * @param mode Sort mode: inner, before, after
     */
    public void changeSort(Long dragNodeId, Long targetNodeId, String mode, Long userId) {
        log.info("Changing sort, dragNodeId={}, targetNodeId={}, mode={}", dragNodeId, targetNodeId, mode);
        NewsCollectNode dragNode = newsCollectNodeRepository.findById(dragNodeId)
                .orElseThrow(() -> new IllegalArgumentException("Drag node not found, id=" + dragNodeId));
        NewsCollectNode targetNode = newsCollectNodeRepository.findById(targetNodeId)
                .orElseThrow(() -> new IllegalArgumentException("Target node not found, id=" + targetNodeId));
        // 归属校验：仅所属收藏夹创建人可拖拽排序（R2-G 中危 IDOR）
        requireNodeOwner(dragNode, userId, "无权调整他人收藏夹排序");
        requireNodeOwner(targetNode, userId, "无权调整他人收藏夹排序");

        int targetSort = targetNode.getSort();
        switch (mode.toLowerCase()) {
            case "inner" -> {
                dragNode.setParentId(targetNodeId);
                dragNode.setSort(0);
            }
            case "before" -> {
                dragNode.setParentId(targetNode.getParentId());
                dragNode.setSort(targetSort - 1);
            }
            case "after" -> {
                dragNode.setParentId(targetNode.getParentId());
                dragNode.setSort(targetSort + 1);
            }
            default -> throw new IllegalArgumentException("Invalid sort mode: " + mode);
        }
        dragNode.setUpdateTime(LocalDateTime.now());
        newsCollectNodeRepository.save(dragNode);
    }

    // ==================== NewsSolution operations ====================

    /**
     * Create a news solution
     */
    public NewsSolution createSolution(String title, String introduction, Long userId) {
        log.info("Creating solution, title={}", title);
        NewsSolution solution = new NewsSolution();
        solution.setTitle(title);
        solution.setIntroduction(introduction);
        solution.setIsTop(NewsSolution.TOP_NO);
        solution.setIsStat(NewsSolution.STAT_DISABLED);
        solution.setDeleteFlag(0);
        solution.setCreateTime(LocalDateTime.now());
        solution.setUpdateTime(LocalDateTime.now());
        return newsSolutionRepository.save(solution);
    }

    /**
     * Update solution
     */
    public NewsSolution updateSolution(Long id, String title, String introduction) {
        log.info("Updating solution, id={}", id);
        NewsSolution solution = newsSolutionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Solution not found, id=" + id));
        solution.setTitle(title);
        solution.setIntroduction(introduction);
        solution.setUpdateTime(LocalDateTime.now());
        return newsSolutionRepository.save(solution);
    }

    /**
     * Delete solution (logical delete)
     */
    public void deleteSolution(Long id) {
        log.info("Deleting solution, id={}", id);
        newsSolutionRepository.logicalDeleteById(id);
    }

    /**
     * Toggle top status
     */
    public NewsSolution toggleTop(Long id) {
        NewsSolution solution = newsSolutionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Solution not found, id=" + id));
        if (solution.isTopped()) {
            solution.untop();
        } else {
            solution.top();
        }
        return newsSolutionRepository.save(solution);
    }

    /**
     * Get top solutions
     */
    public List<NewsSolution> getTopSolutions() {
        return newsSolutionRepository.findTopSolutions();
    }

    // ==================== NewsSolutionTab operations ====================

    /**
     * Create a tab for solution
     */
    public NewsSolutionTab createTab(Long solutionId, String tabName, Long parentId) {
        log.info("Creating tab, solutionId={}, tabName={}", solutionId, tabName);
        NewsSolutionTab tab = new NewsSolutionTab();
        tab.setNewsSolutionId(solutionId);
        tab.setTabName(tabName);
        tab.setParentId(parentId != null ? parentId : NewsSolutionTab.ROOT_PARENT_ID);
        tab.setSort(0);
        tab.setDeleteFlag(0);
        return newsSolutionTabRepository.save(tab);
    }

    /**
     * Delete tab (logical delete)
     */
    public void deleteTab(Long tabId) {
        log.info("Deleting tab, tabId={}", tabId);
        newsSolutionTabRepository.logicalDeleteById(tabId);
    }

    // ==================== NewsSolutionTheme operations ====================

    /**
     * Create a theme
     */
    public NewsSolutionTheme createTheme(String title, String introduction, String banner,
                                         String columnDictId, Long userId) {
        log.info("Creating theme, title={}", title);
        NewsSolutionTheme theme = new NewsSolutionTheme();
        theme.setTitle(title);
        theme.setIntroduction(introduction);
        theme.setBanner(banner);
        theme.setColumnDictId(columnDictId);
        theme.setDeleteFlag(0);
        theme.setCreateTime(LocalDateTime.now());
        theme.setUpdateTime(LocalDateTime.now());
        return newsSolutionThemeRepository.save(theme);
    }

    /**
     * Update theme
     */
    public NewsSolutionTheme updateTheme(Long id, String title, String introduction, String banner) {
        log.info("Updating theme, id={}", id);
        NewsSolutionTheme theme = newsSolutionThemeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Theme not found, id=" + id));
        theme.setTitle(title);
        theme.setIntroduction(introduction);
        theme.setBanner(banner);
        theme.setUpdateTime(LocalDateTime.now());
        return newsSolutionThemeRepository.save(theme);
    }

    /**
     * Delete theme (logical delete)
     */
    public void deleteTheme(Long id) {
        log.info("Deleting theme, id={}", id);
        newsSolutionThemeRepository.logicalDeleteById(id);
    }

    /**
     * Get all themes
     */
    public List<NewsSolutionTheme> getAllThemes() {
        return newsSolutionThemeRepository.findAll();
    }

    // ==================== Helper methods ====================

    /**
     * 校验当前用户为收藏夹创建人，否则拒绝
     */
    private void requireCollectOwner(NewsCollect collect, Long userId, String message) {
        if (collect.getCreateBy() == null || !collect.getCreateBy().equals(userId)) {
            throw new SecurityException(message);
        }
    }

    /**
     * 校验当前用户为节点所属收藏夹的创建人，否则拒绝
     */
    private void requireNodeOwner(NewsCollectNode node, Long userId, String message) {
        NewsCollect collect = newsCollectRepository.findById(node.getNewsCollectId())
                .orElseThrow(() -> new IllegalArgumentException("News collect not found, id=" + node.getNewsCollectId()));
        requireCollectOwner(collect, userId, message);
    }
}

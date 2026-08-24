package org.flowengine.newscollect.infrastructure.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.newscollect.domain.model.newscollect.entity.NewsCollectNode;
import org.flowengine.newscollect.domain.model.newscollect.repository.NewsCollectNodeRepository;
import org.flowengine.newscollect.infrastructure.mapper.NewsCollectNodeMapper;
import org.flowengine.newscollect.infrastructure.persistence.NewsCollectNodePO;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Implementation of NewsCollectNodeRepository
 */
@Repository
@RequiredArgsConstructor
public class NewsCollectNodeRepositoryImpl implements NewsCollectNodeRepository {

    private final NewsCollectNodeMapper nodeMapper;

    private NewsCollectNode toDomain(NewsCollectNodePO po) {
        NewsCollectNode node = new NewsCollectNode();
        node.setId(po.getId());
        node.setParentId(po.getParentId());
        node.setNewsCollectId(po.getNewsCollectId());
        node.setSort(po.getSort());
        node.setDirName(po.getDirName());
        node.setCreateTime(po.getCreateTime());
        node.setUpdateTime(po.getUpdateTime());
        node.setContentType(po.getContentType());
        node.setNewsId(po.getNewsId());
        node.setDeleteFlag(po.getDeleteFlag());
        return node;
    }

    private NewsCollectNodePO toPO(NewsCollectNode node) {
        NewsCollectNodePO po = new NewsCollectNodePO();
        po.setId(node.getId());
        po.setParentId(node.getParentId());
        po.setNewsCollectId(node.getNewsCollectId());
        po.setSort(node.getSort());
        po.setDirName(node.getDirName());
        po.setCreateTime(node.getCreateTime());
        po.setUpdateTime(node.getUpdateTime());
        po.setContentType(node.getContentType());
        po.setNewsId(node.getNewsId());
        po.setDeleteFlag(node.getDeleteFlag());
        return po;
    }

    @Override
    public NewsCollectNode save(NewsCollectNode node) {
        NewsCollectNodePO po = toPO(node);
        if (po.getId() == null) {
            nodeMapper.insert(po);
        } else {
            nodeMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public Optional<NewsCollectNode> findById(Long id) {
        NewsCollectNodePO po = nodeMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<NewsCollectNode> findByParentId(Long parentId) {
        return nodeMapper.selectByParentId(parentId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<NewsCollectNode> findByNewsCollectId(Long newsCollectId) {
        return nodeMapper.selectByNewsCollectId(newsCollectId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<NewsCollectNode> findRootNodes(Long newsCollectId) {
        return nodeMapper.selectRootNodes(newsCollectId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<NewsCollectNode> findTreeByNewsCollectId(Long newsCollectId) {
        List<NewsCollectNodePO> allNodes = nodeMapper.selectByNewsCollectId(newsCollectId);
        return buildTree(allNodes, 0L);
    }

    private List<NewsCollectNode> buildTree(List<NewsCollectNodePO> allNodes, Long parentId) {
        return allNodes.stream()
                .filter(po -> po.getParentId().equals(parentId))
                .map(po -> {
                    NewsCollectNode node = toDomain(po);
                    node.setSort(parentId.equals(0L) ? po.getSort() : 0);
                    return node;
                })
                .collect(Collectors.toList());
    }

    @Override
    public void logicalDeleteById(Long id) {
        nodeMapper.logicalDeleteById(id);
    }

    @Override
    public void updateSort(Long id, Integer sort) {
        nodeMapper.updateSort(id, sort);
    }

    @Override
    public long countChildren(Long parentId) {
        return nodeMapper.countChildren(parentId);
    }
}

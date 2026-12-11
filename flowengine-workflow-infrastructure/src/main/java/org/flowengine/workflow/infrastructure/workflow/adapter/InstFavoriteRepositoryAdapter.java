package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstFavorite;
import org.flowengine.workflow.domain.repository.InstFavoriteRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstFavoriteMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstFavoritePO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程实例收藏仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class InstFavoriteRepositoryAdapter implements InstFavoriteRepository {

    private final InstFavoriteMapper instFavoriteMapper;

    @Override
    public InstFavorite save(InstFavorite instFavorite) {
        InstFavoritePO po = convertToPO(instFavorite);
        instFavoriteMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public void delete(String userId, String instId) {
        instFavoriteMapper.deleteByUserAndInst(userId, instId);
    }

    /**
     * {@inheritDoc}
     * <p>20261212-chenweihua：AD-002 第三批。与 {@link #delete} 同一条 Mapper 删除，
     * 仅把影响行数原样返回给需要写日志的调用方，返回值不做加工。
     */
    @Override
    public int deleteByUserAndInst(String userId, String instId) {
        return instFavoriteMapper.deleteByUserAndInst(userId, instId);
    }

    @Override
    public boolean existsByUserAndInst(String userId, String instId) {
        return instFavoriteMapper.existsByUserAndInst(userId, instId) > 0;
    }

    @Override
    public int countByUser(String userId) {
        return instFavoriteMapper.countByUser(userId);
    }

    @Override
    public int countByInst(String instId) {
        return instFavoriteMapper.countByInst(instId);
    }

    @Override
    public List<String> selectInstIdsByUser(String userId, int limit, int offset) {
        return instFavoriteMapper.selectInstIdsByUser(userId, limit, offset);
    }

    /**
     * PO 转 领域模型
     */
    private InstFavorite convertToDomain(InstFavoritePO po) {
        if (po == null) {
            return null;
        }
        return InstFavorite.builder()
                .id(po.getId())
                .userId(po.getUserId())
                .instId(po.getInstId())
                .createTime(po.getCreateTime())
                .build();
    }

    /**
     * 领域模型 转 PO
     */
    private InstFavoritePO convertToPO(InstFavorite instFavorite) {
        if (instFavorite == null) {
            return null;
        }
        InstFavoritePO po = new InstFavoritePO();
        po.setId(instFavorite.getId());
        po.setUserId(instFavorite.getUserId());
        po.setInstId(instFavorite.getInstId());
        po.setCreateTime(instFavorite.getCreateTime());
        return po;
    }
}

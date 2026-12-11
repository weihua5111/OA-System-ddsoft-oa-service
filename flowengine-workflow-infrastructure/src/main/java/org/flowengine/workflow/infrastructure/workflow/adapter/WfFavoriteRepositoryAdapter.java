package org.flowengine.workflow.infrastructure.workflow.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.subscription.WfFavorite;
import org.flowengine.workflow.domain.repository.WfFavoriteRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfFavoriteMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfFavoritePO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程收藏仓储适配器实现。
 *
 * <p> 第 6 批新增：领域模型 {@link WfFavorite} 与持久化模型
 * {@link WfFavoritePO} 之间手写逐字段互转，通过 {@link WfFavoriteMapper} 落库。
 * 不使用反射/BeanUtils，不吞异常。
 *
 */
@Component
@RequiredArgsConstructor
public class WfFavoriteRepositoryAdapter implements WfFavoriteRepository {

    private final WfFavoriteMapper wfFavoriteMapper;

    @Override
    public WfFavorite findByUserAndTarget(String userId, String favoriteType, String procKey,
                                          String instId, String status) {
        return convertToDomain(wfFavoriteMapper.selectByUserAndTarget(userId, favoriteType, procKey, instId, status));
    }

    @Override
    public void save(WfFavorite favorite) {
        wfFavoriteMapper.insert(convertToPO(favorite));
    }

    @Override
    public void update(WfFavorite favorite) {
        wfFavoriteMapper.updateById(convertToPO(favorite));
    }

    @Override
    public List<WfFavorite> findByUserIdAndStatus(String userId, String status) {
        return convertToDomainList(wfFavoriteMapper.selectByUserIdAndStatus(userId, status));
    }

    @Override
    public List<WfFavorite> findPageByUser(String userId, String favoriteType, String status,
                                           String keyword, int pageNo, int pageSize) {
        LambdaQueryWrapper<WfFavoritePO> query = buildQuery(userId, favoriteType, status, keyword)
                .orderByDesc(WfFavoritePO::getFavoriteTime);
        Page<WfFavoritePO> resultPage = wfFavoriteMapper.selectPage(new Page<>(pageNo, pageSize), query);
        return convertToDomainList(resultPage.getRecords());
    }

    @Override
    public long countByUser(String userId, String favoriteType, String status, String keyword) {
        return wfFavoriteMapper.selectCount(buildQuery(userId, favoriteType, status, keyword));
    }

    /**
     * 构建用户收藏过滤条件（与旧 service 内联 Wrappers 语义保持一致）。
     */
    private LambdaQueryWrapper<WfFavoritePO> buildQuery(String userId, String favoriteType,
                                                        String status, String keyword) {
        LambdaQueryWrapper<WfFavoritePO> query = Wrappers.<WfFavoritePO>lambdaQuery()
                .eq(WfFavoritePO::getUserId, userId)
                .eq(WfFavoritePO::getFavoriteType, favoriteType)
                .eq(WfFavoritePO::getStatus, status)
                .eq(WfFavoritePO::getDelFlag, 0);
        if (keyword != null && !keyword.isBlank()) {
            query.and(w -> w.like(WfFavoritePO::getProcKey, keyword).or().like(WfFavoritePO::getProcName, keyword));
        }
        return query;
    }

    private List<WfFavorite> convertToDomainList(List<WfFavoritePO> pos) {
        if (pos == null) {
            return List.of();
        }
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    private WfFavorite convertToDomain(WfFavoritePO po) {
        if (po == null) {
            return null;
        }
        WfFavorite f = new WfFavorite();
        f.setId(po.getId());
        f.setFavoriteId(po.getFavoriteId());
        f.setFavoriteType(po.getFavoriteType());
        f.setProcKey(po.getProcKey());
        f.setProcId(po.getProcId());
        f.setProcName(po.getProcName());
        f.setInstId(po.getInstId());
        f.setInstName(po.getInstName());
        f.setUserId(po.getUserId());
        f.setUserName(po.getUserName());
        f.setFolderName(po.getFolderName());
        f.setStatus(po.getStatus());
        f.setFavoriteTime(po.getFavoriteTime());
        f.setRemoveTime(po.getRemoveTime());
        f.setCreateTime(po.getCreateTime());
        f.setTenantId(po.getTenantId());
        f.setDelFlag(po.getDelFlag());
        return f;
    }

    private WfFavoritePO convertToPO(WfFavorite f) {
        if (f == null) {
            return null;
        }
        WfFavoritePO po = new WfFavoritePO();
        po.setId(f.getId());
        po.setFavoriteId(f.getFavoriteId());
        po.setFavoriteType(f.getFavoriteType());
        po.setProcKey(f.getProcKey());
        po.setProcId(f.getProcId());
        po.setProcName(f.getProcName());
        po.setInstId(f.getInstId());
        po.setInstName(f.getInstName());
        po.setUserId(f.getUserId());
        po.setUserName(f.getUserName());
        po.setFolderName(f.getFolderName());
        po.setStatus(f.getStatus());
        po.setFavoriteTime(f.getFavoriteTime());
        po.setRemoveTime(f.getRemoveTime());
        po.setCreateTime(f.getCreateTime());
        po.setTenantId(f.getTenantId());
        po.setDelFlag(f.getDelFlag());
        return po;
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByProcKey(String procKey) {
        return wfFavoriteMapper.deleteByProcKey(procKey);
    }
}

package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvPortal;
import org.flowengine.reservation.domain.repository.FeRsvPortalRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvPortalMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvPortalConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.reservation.infrastructure.persistence.FeRsvPortalPO;

/**
 * 门户配置仓储实现。
 * 20261007-chenweihua：与 avue 模块同一套约定——显式 del_flag 条件、显式逻辑删除，
 * 不依赖 @TableLogic 自动拦截（本项目手工创建 SqlSessionFactory，全局逻辑删除配置未必生效）。
 *
 * <p>类放在 domain.repository.impl 包而非 infrastructure 包下，与 avue 保持一致：
 * 「实现哪个端口」是领域层的知识，实现细节才是基础设施层的知识。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvPortalRepositoryImpl implements FeRsvPortalRepository {

    private final FeRsvPortalMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeRsvPortal selectByPortalKey(String portalKey) {
        if (StringUtils.isBlank(portalKey)) {
            return null;
        }
        // 20261009-chenweihua：原先走 XML + 手写 resultMap。改为条件构造器后，
        // jsonb 列的读取由 PO 上的 JsonbTypeHandler（rs.getString）承担，
        // 不再需要「PGobject 自动映射不可靠」那套顾虑；投影仍只取这 5 列（规范 §5.7 零 XML）。
        LambdaQueryWrapper<FeRsvPortalPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeRsvPortalPO::getId, FeRsvPortalPO::getCode, FeRsvPortalPO::getName,
                        FeRsvPortalPO::getBizForm, FeRsvPortalPO::getUpdateTime)
                .eq(FeRsvPortalPO::getPortalKey, portalKey.trim())
                .eq(FeRsvPortalPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvPortalConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FeRsvPortal selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvPortalPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPortalPO::getId, id)
                .eq(FeRsvPortalPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvPortalConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvPortal> listByBizForm(String bizForm) {
        LambdaQueryWrapper<FeRsvPortalPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPortalPO::getDelFlag, NOT_DELETED)
                .eq(StringUtils.isNotBlank(bizForm), FeRsvPortalPO::getBizForm, bizForm)
                .orderByDesc(FeRsvPortalPO::getCreateTime);
        return mapper.selectList(wrapper).stream().map(FeRsvPortalConverter::toDomain).toList();
    }

    @Override
    public PageResult<FeRsvPortal> selectPage(int pageNum, int pageSize, String bizForm, String keyword) {
        LambdaQueryWrapper<FeRsvPortalPO> wrapper = new LambdaQueryWrapper<>();
        // 列表页不展示配色令牌、首页区块、文案表，这些 jsonb 字段体积远大于其余字段之和，
        // 全量返回既拖慢查询又白占带宽；需要详情时走 selectByPortalKey 单独取。
        wrapper.select(FeRsvPortalPO::getId, FeRsvPortalPO::getCode, FeRsvPortalPO::getName,
                FeRsvPortalPO::getBizForm, FeRsvPortalPO::getPortalKey, FeRsvPortalPO::getSiteName,
                FeRsvPortalPO::getBrandColor, FeRsvPortalPO::getThemeMode, FeRsvPortalPO::getStatus,
                FeRsvPortalPO::getParentId, FeRsvPortalPO::getCreateBy, FeRsvPortalPO::getCreateTime,
                FeRsvPortalPO::getUpdateBy, FeRsvPortalPO::getUpdateTime);
        wrapper.eq(FeRsvPortalPO::getDelFlag, NOT_DELETED);
        wrapper.eq(StringUtils.isNotBlank(bizForm), FeRsvPortalPO::getBizForm, bizForm);
        if (StringUtils.isNotBlank(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(FeRsvPortalPO::getName, kw).or().like(FeRsvPortalPO::getCode, kw)
                    .or().like(FeRsvPortalPO::getPortalKey, kw));
        }
        wrapper.orderByDesc(FeRsvPortalPO::getCreateTime);
        Page<FeRsvPortalPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvPortalConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public int insert(FeRsvPortal portal) {
        return mapper.insert(FeRsvPortalConverter.toPO(portal));
    }

    @Override
    public int update(FeRsvPortal portal) {
        return mapper.updateById(FeRsvPortalConverter.toPO(portal));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvPortalPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvPortalPO::getId, id)
                .eq(FeRsvPortalPO::getDelFlag, NOT_DELETED)
                .set(FeRsvPortalPO::getDelFlag, DELETED)
                .set(FeRsvPortalPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvPortalConverter.toPO(null), wrapper);
    }

    @Override
    public boolean existsByPortalKey(String portalKey, Long excludePortalId) {
        if (StringUtils.isBlank(portalKey)) {
            return false;
        }
        LambdaQueryWrapper<FeRsvPortalPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeRsvPortalPO::getId)
                .eq(FeRsvPortalPO::getPortalKey, portalKey.trim())
                .eq(FeRsvPortalPO::getDelFlag, NOT_DELETED);
        // 改门户标识时要把自身排除掉，否则查到自己必然判重，用户永远改不了标识
        wrapper.ne(excludePortalId != null, FeRsvPortalPO::getId, excludePortalId);
        wrapper.last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }

    @Override
    public boolean existsChild(Long parentId) {
        if (parentId == null) {
            return false;
        }
        LambdaQueryWrapper<FeRsvPortalPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeRsvPortalPO::getId)
                .eq(FeRsvPortalPO::getParentId, parentId)
                .eq(FeRsvPortalPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }
}

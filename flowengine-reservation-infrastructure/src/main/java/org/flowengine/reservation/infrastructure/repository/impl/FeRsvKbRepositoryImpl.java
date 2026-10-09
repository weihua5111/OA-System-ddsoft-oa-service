package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvKb;
import org.flowengine.reservation.domain.repository.FeRsvKbRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvKbMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.FeRsvKbPO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvKbConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/**
 * 知识库仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvKbRepositoryImpl implements FeRsvKbRepository {

    private final FeRsvKbMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeRsvKb selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvKbPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvKbPO::getId, id)
                .eq(FeRsvKbPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvKbConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvKb> listByFaultCode(Long faultCodeId, int limit) {
        if (faultCodeId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvKbPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvKbPO::getFaultCodeId, faultCodeId)
                .eq(FeRsvKbPO::getDelFlag, NOT_DELETED)
                // 有帮助的排前面：受理时带出的历史解法，无帮助的排在后面不占视野
                .orderByDesc(FeRsvKbPO::getHelpfulCount)
                .orderByDesc(FeRsvKbPO::getViewCount)
                .last("LIMIT " + normalizeLimit(limit));
        return mapper.selectList(wrapper).stream().map(FeRsvKbConverter::toDomain).toList();
    }

    @Override
    public PageResult<FeRsvKb> selectPage(int pageNum, int pageSize, Long faultCodeId, String status, String keyword) {
        LambdaQueryWrapper<FeRsvKbPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvKbPO::getDelFlag, NOT_DELETED)
                .eq(faultCodeId != null, FeRsvKbPO::getFaultCodeId, faultCodeId)
                .eq(StringUtils.isNotBlank(status), FeRsvKbPO::getStatus, status)
                .like(StringUtils.isNotBlank(keyword), FeRsvKbPO::getTitle, keyword)
                // 列表页只展示标题与摘要，显式列出需要的列排除 content：
                // 知识库正文普遍较长，全量返回既拖慢查询又白占网络
                .select(FeRsvKbPO::getId, FeRsvKbPO::getTitle, FeRsvKbPO::getFaultCodeId, FeRsvKbPO::getTags,
                        FeRsvKbPO::getViewCount, FeRsvKbPO::getHelpfulCount, FeRsvKbPO::getStatus,
                        FeRsvKbPO::getRemark, FeRsvKbPO::getCreateBy, FeRsvKbPO::getCreateTime)
                .orderByDesc(FeRsvKbPO::getHelpfulCount)
                .orderByDesc(FeRsvKbPO::getViewCount);
        Page<FeRsvKbPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvKbConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FeRsvKb kb) {
        FeRsvKbPO _po = FeRsvKbConverter.toPO(kb);
        mapper.insert(_po);
        kb.setId(_po.getId());
        return kb.getId();
    }

    @Override
    public int update(FeRsvKb kb) {
        return mapper.updateById(FeRsvKbConverter.toPO(kb));
    }

    @Override
    public int increaseViewCount(Long id) {
        return id == null ? 0 : mapper.increaseViewCount(id);
    }

    @Override
    public int increaseHelpfulCount(Long id) {
        return id == null ? 0 : mapper.increaseHelpfulCount(id);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvKbPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvKbPO::getId, id)
                .eq(FeRsvKbPO::getDelFlag, NOT_DELETED)
                .set(FeRsvKbPO::getDelFlag, DELETED)
                .set(FeRsvKbPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvKbConverter.toPO(null), wrapper);
    }

    private static int normalizeLimit(int limit) {
        if (limit <= 0) {
            return 10;
        }
        return Math.min(limit, 200);
    }
}

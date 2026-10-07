package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvKb;
import org.flowengine.reservation.domain.repository.FeRsvKbRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvKbMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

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
        LambdaQueryWrapper<FeRsvKb> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvKb::getId, id)
                .eq(FeRsvKb::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvKb> listByFaultCode(Long faultCodeId, int limit) {
        if (faultCodeId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvKb> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvKb::getFaultCodeId, faultCodeId)
                .eq(FeRsvKb::getDelFlag, NOT_DELETED)
                // 有帮助的排前面：受理时带出的历史解法，无帮助的排在后面不占视野
                .orderByDesc(FeRsvKb::getHelpfulCount)
                .orderByDesc(FeRsvKb::getViewCount)
                .last("LIMIT " + normalizeLimit(limit));
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<FeRsvKb> selectPage(IPage<FeRsvKb> page, Long faultCodeId, String status, String keyword) {
        LambdaQueryWrapper<FeRsvKb> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvKb::getDelFlag, NOT_DELETED)
                .eq(faultCodeId != null, FeRsvKb::getFaultCodeId, faultCodeId)
                .eq(StringUtils.isNotBlank(status), FeRsvKb::getStatus, status)
                .like(StringUtils.isNotBlank(keyword), FeRsvKb::getTitle, keyword)
                // 列表页只展示标题与摘要，显式列出需要的列排除 content：
                // 知识库正文普遍较长，全量返回既拖慢查询又白占网络
                .select(FeRsvKb::getId, FeRsvKb::getTitle, FeRsvKb::getFaultCodeId, FeRsvKb::getTags,
                        FeRsvKb::getViewCount, FeRsvKb::getHelpfulCount, FeRsvKb::getStatus,
                        FeRsvKb::getRemark, FeRsvKb::getCreateBy, FeRsvKb::getCreateTime)
                .orderByDesc(FeRsvKb::getHelpfulCount)
                .orderByDesc(FeRsvKb::getViewCount);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public Long insert(FeRsvKb kb) {
        mapper.insert(kb);
        return kb.getId();
    }

    @Override
    public int update(FeRsvKb kb) {
        return mapper.updateById(kb);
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
        LambdaUpdateWrapper<FeRsvKb> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvKb::getId, id)
                .eq(FeRsvKb::getDelFlag, NOT_DELETED)
                .set(FeRsvKb::getDelFlag, DELETED)
                .set(FeRsvKb::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private static int normalizeLimit(int limit) {
        if (limit <= 0) {
            return 10;
        }
        return Math.min(limit, 200);
    }
}
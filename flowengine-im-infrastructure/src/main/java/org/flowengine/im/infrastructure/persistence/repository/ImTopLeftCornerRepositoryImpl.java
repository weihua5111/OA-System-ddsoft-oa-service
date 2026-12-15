package org.flowengine.im.infrastructure.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.im.domain.model.aggregate.ImTopLeftCorner;
import org.flowengine.im.domain.model.value.CornerPosition;
import org.flowengine.im.domain.model.value.UrlType;
import org.flowengine.im.domain.repository.ImTopLeftCornerRepository;
import org.flowengine.infrastructure.im.mapper.ImTopLeftCornerMapper;
import org.flowengine.infrastructure.im.po.ImTopLeftCornerPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * ImTopLeftCorner Repository Implementation
 * <p>
 * Infrastructure layer repository implementation for corner UI customization
 *
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImTopLeftCornerRepositoryImpl implements ImTopLeftCornerRepository {

    private final ImTopLeftCornerMapper mapper;

    @Override
    public List<ImTopLeftCorner> findAll() {
        List<ImTopLeftCornerPO> pos = mapper.selectList(null);
        return toDomainList(pos);
    }

    @Override
    public ImTopLeftCorner save(ImTopLeftCorner corner) {
        ImTopLeftCornerPO po = toPO(corner);
        if (corner.getId() == null) {
            mapper.insert(po);
            corner.setId(po.getId());
            log.info("Corner created, id={}", po.getId());
        } else {
            mapper.updateById(po);
            log.info("Corner updated, id={}", corner.getId());
        }
        return corner;
    }

    @Override
    public Optional<ImTopLeftCorner> findById(Long id) {
        ImTopLeftCornerPO po = mapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public Optional<ImTopLeftCorner> findById(String id) {
        ImTopLeftCornerPO po = mapper.selectById(Long.parseLong(id));
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<ImTopLeftCorner> findByUserId(Long userId) {
        LambdaQueryWrapper<ImTopLeftCornerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImTopLeftCornerPO::getUserId, userId)
                .orderByAsc(ImTopLeftCornerPO::getCornerOrder)
                .orderByAsc(ImTopLeftCornerPO::getId);
        List<ImTopLeftCornerPO> pos = mapper.selectList(wrapper);
        return toDomainList(pos);
    }

    @Override
    public List<ImTopLeftCorner> findActiveByUserId(Long userId) {
        List<ImTopLeftCornerPO> pos = mapper.selectActiveByUserId(userId, LocalDateTime.now());
        return toDomainList(pos);
    }

    @Override
    public PageResult<ImTopLeftCorner> findByUserIdPage(int pageNum, int pageSize, Long userId) {
        // M4 im I1 纯化：分页对象在适配器内部组装，翻页拦截行为与端口泄漏时逐字一致
        IPage<ImTopLeftCornerPO> poPage = mapper.selectByUserIdPage(
                new Page<>(pageNum, pageSize),
                userId
        );
        return PageResult.of(toDomainList(poPage.getRecords()), poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public void deleteById(Long id) {
        mapper.deleteById(id);
        log.info("Corner deleted, id={}", id);
    }

    @Override
    public void deleteById(String id) {
        mapper.deleteById(Long.parseLong(id));
        log.info("Corner deleted, id={}", id);
    }

    @Override
    public ImTopLeftCorner update(ImTopLeftCorner corner) {
        ImTopLeftCornerPO po = toPO(corner);
        corner.setUpdateTime(LocalDateTime.now());
        mapper.updateById(po);
        log.info("Corner updated, id={}", corner.getId());
        return corner;
    }

    @Override
    public void incrementClickCount(Long id) {
        mapper.incrementClickCount(id);
        log.info("Corner click count incremented, id={}", id);
    }

    @Override
    public void incrementShowCount(Long id) {
        mapper.incrementShowCount(id);
        log.info("Corner show count incremented, id={}", id);
    }

    @Override
    public List<ImTopLeftCorner> findByUserIdAndPosition(Long userId, CornerPosition position) {
        LambdaQueryWrapper<ImTopLeftCornerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImTopLeftCornerPO::getUserId, userId)
                .eq(ImTopLeftCornerPO::getCornerPosition, position.code())
                .orderByAsc(ImTopLeftCornerPO::getCornerOrder);
        List<ImTopLeftCornerPO> pos = mapper.selectList(wrapper);
        return toDomainList(pos);
    }

    private ImTopLeftCorner toDomain(ImTopLeftCornerPO po) {
        if (po == null) {
            return null;
        }
        ImTopLeftCorner corner = new ImTopLeftCorner();
        corner.setId(po.getId());
        corner.setUserId(po.getUserId());
        corner.setCornerName(po.getCornerName());
        corner.setPhoto(po.getPhoto());
        corner.setPosition(CornerPosition.fromCode(po.getCornerPosition()));
        corner.setFrontZone(po.getFrontZone());
        corner.setUrlType(UrlType.fromCode(po.getUrlType()));
        corner.setCornerUrl(po.getCornerUrl());
        corner.setUrlContent(po.getUrlContent());
        corner.setCornerOrder(po.getCornerOrder());
        corner.setIsEnabled(po.getIsEnabled());
        corner.setShowCondition(po.getShowCondition());
        corner.setStartTime(po.getStartTime());
        corner.setEndTime(po.getEndTime());
        corner.setClickCount(po.getClickCount());
        corner.setShowCount(po.getShowCount());
        corner.setCreateBy(po.getCreateBy());
        corner.setCreateTime(po.getCreateTime());
        corner.setUpdateBy(po.getUpdateBy());
        corner.setUpdateTime(po.getUpdateTime());
        return corner;
    }

    private ImTopLeftCornerPO toPO(ImTopLeftCorner corner) {
        ImTopLeftCornerPO po = new ImTopLeftCornerPO();
        po.setId(corner.getId());
        po.setUserId(corner.getUserId());
        po.setCornerName(corner.getCornerName());
        po.setPhoto(corner.getPhoto());
        po.setCornerPosition(corner.getPosition() != null ? corner.getPosition().code() : null);
        po.setFrontZone(corner.getFrontZone());
        po.setUrlType(corner.getUrlType() != null ? corner.getUrlType().code() : null);
        po.setCornerUrl(corner.getCornerUrl());
        po.setUrlContent(corner.getUrlContent());
        po.setCornerOrder(corner.getCornerOrder());
        po.setIsEnabled(corner.getIsEnabled());
        po.setShowCondition(corner.getShowCondition());
        po.setStartTime(corner.getStartTime());
        po.setEndTime(corner.getEndTime());
        po.setClickCount(corner.getClickCount());
        po.setShowCount(corner.getShowCount());
        po.setCreateBy(corner.getCreateBy());
        po.setCreateTime(corner.getCreateTime());
        po.setUpdateBy(corner.getUpdateBy());
        po.setUpdateTime(corner.getUpdateTime());
        po.setDelFlag(corner.getDelFlag());
        po.setRemark(corner.getRemark());
        return po;
    }

    private List<ImTopLeftCorner> toDomainList(List<ImTopLeftCornerPO> pos) {
        if (pos == null) {
            return new ArrayList<>();
        }
        return pos.stream().map(this::toDomain).toList();
    }
}

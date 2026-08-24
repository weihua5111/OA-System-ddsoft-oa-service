package org.flowengine.application.im.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImTopLeftCornerApplicationService;
import org.flowengine.im.domain.model.aggregate.ImTopLeftCorner;
import org.flowengine.im.domain.repository.ImTopLeftCornerRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * ImTopLeftCorner Application Service Implementation
 * <p>
 * DDD Application Layer:
 * - Delegates to domain repository
 * - Transaction management
 * - No domain logic
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImTopLeftCornerApplicationServiceImpl implements ImTopLeftCornerApplicationService {

    private final ImTopLeftCornerRepository cornerRepository;

    @Override
    public List<ImTopLeftCorner> getMyCorners(Long userId) {
        if (userId == null) {
            return List.of();
        }
        log.info("[Corner] Get corners for userId={}", userId);
        return cornerRepository.findByUserId(userId);
    }

    @Override
    public ImTopLeftCorner getById(Long id) {
        if (id == null) {
            return null;
        }
        log.info("[Corner] Get corner by id={}", id);
        return cornerRepository.findById(id).orElse(null);
    }

    @Override
    public List<ImTopLeftCorner> getActiveCorners(Long userId) {
        if (userId == null) {
            return List.of();
        }
        log.info("[Corner] Get active corners for userId={}", userId);
        List<ImTopLeftCorner> corners = cornerRepository.findActiveByUserId(userId);
        for (ImTopLeftCorner corner : corners) {
            corner.recordShow();
            cornerRepository.incrementShowCount(corner.getId());
        }
        return corners;
    }

    @Override
    public IPage<ImTopLeftCorner> getCornersPage(Long userId, int page, int size) {
        if (userId == null) {
            return new Page<>(page, size);
        }
        log.info("[Corner] Get corners page for userId={}, page={}, size={}", userId, page, size);
        Page<ImTopLeftCorner> pageRequest = new Page<>(page, size);
        return cornerRepository.findByUserIdPage(pageRequest, userId);
    }

    @Override
    public ImTopLeftCorner create(ImTopLeftCorner corner, String userId) {
        log.info("[Corner] Create corner for userId={}, name={}", userId, corner.getCornerName());
        corner.setCreateBy(userId);
        corner.setUpdateBy(userId);
        return cornerRepository.save(corner);
    }

    @Override
    public ImTopLeftCorner update(ImTopLeftCorner corner, String userId) {
        log.info("[Corner] Update corner id={}, userId={}", corner.getId(), userId);
        corner.setUpdateBy(userId);
        corner.setUpdateTime(java.time.LocalDateTime.now());
        return cornerRepository.save(corner);
    }

    @Override
    public void delete(Long id, String userId) {
        log.info("[Corner] Delete corner id={}, userId={}", id, userId);
        cornerRepository.deleteById(id);
    }

    @Override
    public void enable(Long id, String userId) {
        log.info("[Corner] Enable corner id={}, userId={}", id, userId);
        ImTopLeftCorner corner = cornerRepository.findById(id).orElse(null);
        if (corner != null) {
            corner.enable();
            corner.setUpdateBy(userId);
            cornerRepository.save(corner);
        }
    }

    @Override
    public void disable(Long id, String userId) {
        log.info("[Corner] Disable corner id={}, userId={}", id, userId);
        ImTopLeftCorner corner = cornerRepository.findById(id).orElse(null);
        if (corner != null) {
            corner.disable();
            corner.setUpdateBy(userId);
            cornerRepository.save(corner);
        }
    }

    @Override
    public void recordClick(Long id) {
        log.info("[Corner] Record click for corner id={}", id);
        cornerRepository.incrementClickCount(id);
    }
}

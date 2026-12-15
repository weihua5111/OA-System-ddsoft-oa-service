package org.flowengine.application.im.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImTopLeftCornerApplicationService;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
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
        // M4 im I1 纯化后按原样重建 IPage（口径照 studio B3：records/total 与端口泄漏时一致，api 零改动）
        PageResult<ImTopLeftCorner> pageResult = cornerRepository.findByUserIdPage(page, size, userId);
        Page<ImTopLeftCorner> result = new Page<>(page, size);
        result.setRecords(pageResult.getRows());
        result.setTotal(pageResult.getTotal());
        return result;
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
        assertOwned(corner, userId);
        corner.setUpdateBy(userId);
        corner.setUpdateTime(java.time.LocalDateTime.now());
        return cornerRepository.save(corner);
    }

    @Override
    public void delete(Long id, String userId) {
        log.info("[Corner] Delete corner id={}, userId={}", id, userId);
        assertOwned(requireExisting(id), userId);
        cornerRepository.deleteById(id);
    }

    @Override
    public void enable(Long id, String userId) {
        log.info("[Corner] Enable corner id={}, userId={}", id, userId);
        ImTopLeftCorner corner = requireExisting(id);
        assertOwned(corner, userId);
        corner.enable();
        corner.setUpdateBy(userId);
        cornerRepository.save(corner);
    }

    @Override
    public void disable(Long id, String userId) {
        log.info("[Corner] Disable corner id={}, userId={}", id, userId);
        ImTopLeftCorner corner = requireExisting(id);
        assertOwned(corner, userId);
        corner.disable();
        corner.setUpdateBy(userId);
        cornerRepository.save(corner);
    }

    @Override
    public void recordClick(Long id) {
        log.info("[Corner] Record click for corner id={}", id);
        cornerRepository.incrementClickCount(id);
    }

    /**
     * 按 id 取配置，不存在时直接拒绝。
     * <p>
     * 原先 enable/disable 用 {@code findById().orElse(null)} 再判空，
     * 之后什么都不做就静默返回 200 —— 调用方分不清"成功了"和"这行根本不存在"。
     * 这里统一抛业务异常，让调用方拿到明确反馈。
     */
    private ImTopLeftCorner requireExisting(Long id) {
        return cornerRepository.findById(id)
                .orElseThrow(() -> new ServiceException("Corner not found: " + id));
    }

    /**
     * 归属校验。
     * <p>
     * update/delete/enable/disable 原先只把 userId 当审计字段写进
     * update_by，从不与该行真正的 owner 比对，等于任意登录用户都能改/删/启停他人的左上角配置。
     * <p>
     * <b>为什么放在服务层而不是 Controller</b>：Controller 有 8 个入口，逐个贴校验迟早会漏
     * （本轮审计就发现 getById、recordClick 两个入口连身份都没取）。校验下沉到唯一出口后，
     * 新增调用方默认受保护，而不是默认不受保护。
     * <p>
     * <b>为什么不返回 false / null</b>：这些方法返回值已被 Controller 的响应结构占用，
     * 抛业务异常能让全局异常处理器统一转成失败响应，不必在每个 Controller 里重复判空。
     * <p>
     * 比较用 String 口径是因为上层 userId 是字符串形态；Long 常量在前，避免 owner 为 null 时 NPE。
     */
    private void assertOwned(ImTopLeftCorner corner, String userId) {
        if (corner == null) {
            throw new ServiceException("Corner not found");
        }
        Long owner = corner.getUserId();
        boolean owned = owner != null && userId != null && String.valueOf(owner).equals(userId);
        if (!owned) {
            log.warn("[Corner] Ownership check failed: cornerId={}, owner={}, caller={}",
                    corner.getId(), owner, userId);
            throw new ServiceException("无权操作他人的 Corner 配置");
        }
    }
}

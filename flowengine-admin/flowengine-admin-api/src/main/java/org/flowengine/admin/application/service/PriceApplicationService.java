package org.flowengine.admin.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.PriceAuditDTO;
import org.flowengine.admin.application.dto.PriceQueryDTO;
import org.flowengine.admin.application.dto.PriceSaveDTO;
import org.flowengine.admin.application.vo.PriceStatisticsVO;
import org.flowengine.admin.domain.model.market.entity.PriceAuditEntity;
import org.flowengine.admin.domain.model.market.entity.PriceEntity;
import org.flowengine.admin.infrastructure.mapper.PriceAuditMapper;
import org.flowengine.admin.infrastructure.mapper.PriceMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.security.SecureRandom;

/**
 * 价格应用服务
 * 处理价格管理相关业务逻辑
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PriceApplicationService {

    /** 20261018-chenweihua-安全整改（L-7）：ID/物理文件名后缀改用密码学安全随机源。 */
    /** Math.random() 是线性同余发生器，观测若干次输出即可推算后续值，文件名与业务 ID 可被预测。 */
    private static final SecureRandom ID_RANDOM = new SecureRandom();

    private final PriceMapper priceMapper;
    private final PriceAuditMapper priceAuditMapper;

    /**
     * 获取价格审核记录
     */
    public List<PriceAuditEntity> getAuditRecords(String priceId) {
        return priceAuditMapper.selectByPriceId(priceId);
    }

    /**
     * 提交价格审核
     */
    @Transactional(rollbackFor = Exception.class)
    public void submitForAudit(String priceId, PriceAuditDTO dto) {
        PriceEntity price = priceMapper.selectByPriceId(priceId);
        if (price == null) {
            throw new IllegalArgumentException("价格不存在");
        }

        PriceAuditEntity audit = new PriceAuditEntity();
        audit.setId(generateId());
        audit.setPriceId(priceId);
        audit.setAuditStatus(PriceAuditEntity.STATUS_PENDING);
        if (dto != null) {
            audit.setRemark(dto.getRemark());
        }
        audit.setCreateBy("admin");
        audit.setCreateTime(LocalDateTime.now());

        priceAuditMapper.insert(audit);
        log.info("提交价格审核成功: priceId={}, auditId={}", priceId, audit.getId());
    }

    /**
     * 审核价格（通过/拒绝）
     */
    @Transactional(rollbackFor = Exception.class)
    public void auditPrice(String priceId, PriceAuditDTO dto) {
        PriceAuditEntity audit = priceAuditMapper.selectByPriceId(priceId).stream()
                .filter(a -> PriceAuditEntity.STATUS_PENDING.equals(a.getAuditStatus()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("没有待审核的记录"));

        audit.setAuditStatus(dto.getAuditStatus());
        audit.setAuditOpinion(dto.getAuditOpinion());
        audit.setAuditor(dto.getAuditor() != null ? dto.getAuditor() : "admin");
        audit.setAuditTime(LocalDateTime.now());
        audit.setRemark(dto.getRemark());

        priceAuditMapper.updateById(audit);

        if (PriceAuditEntity.STATUS_APPROVED.equals(dto.getAuditStatus())) {
            priceMapper.updateState(priceId, PriceEntity.STATE_ONLINE);
        }

        log.info("审核价格成功: priceId={}, status={}", priceId, dto.getAuditStatus());
    }

    /**
     * 分页查询价格列表
     */
    public IPage<PriceEntity> findPage(PriceQueryDTO query) {
        Page<PriceEntity> page = new Page<>(
                query.getPageNum() != null ? query.getPageNum() : 1,
                query.getPageSize() != null ? query.getPageSize() : 10
        );
        return priceMapper.selectPricePage(
                page,
                query.getName(),
                query.getProductName(),
                query.getCreateBy(),
                query.getState()
        );
    }

    /**
     * 根据价格ID查询详情
     */
    public PriceEntity getById(String priceId) {
        return priceMapper.selectByPriceId(priceId);
    }

    /**
     * 获取价格统计信息
     */
    public PriceStatisticsVO getStatistics() {
        long total = priceMapper.countTotal();
        long online = priceMapper.countOnline();
        long offline = priceMapper.countOffline();
        return PriceStatisticsVO.of(total, online, offline);
    }

    /**
     * 创建价格
     */
    @Transactional(rollbackFor = Exception.class)
    public PriceEntity create(PriceSaveDTO dto) {
        PriceEntity price = new PriceEntity();
        price.setPriceId(generateId());
        price.setName(dto.getName());
        price.setProductId(dto.getSelectedProductId());
        price.setSelectedProductId(dto.getSelectedProductId());
        price.setSelectedVersionId(dto.getSelectedVersionId());
        price.setSelectedVersionName(dto.getSelectedVersionName());
        price.setSpecifications(dto.getSpecifications());
        price.setSpecificationsContent(dto.getSpecificationsContent());
        price.setSelectedVersionPrice(dto.getSelectedVersionPrice());
        price.setState(PriceEntity.STATE_ONLINE);
        price.setShoppingCart(dto.getShoppingCart() != null ? dto.getShoppingCart() : true);
        price.setBuyNow(dto.getBuyNow() != null ? dto.getBuyNow() : true);
        price.setIndependentImage(dto.getIndependentImage() != null ? dto.getIndependentImage() : false);
        price.setUserCoefficient(dto.getUserCoefficient());
        price.setRefundDays(dto.getRefundDays());
        price.setPaymentNotificationEmail(dto.getPaymentNotificationEmail());
        price.setParams(dto.getParams());
        price.setCopywriting(dto.getCopywriting());
        price.setCoverImage(dto.getCoverImage());
        price.setPreviewImages(dto.getPreviewImages());
        price.setTenantId(dto.getTenantId());
        price.setDelFlag("0");

        priceMapper.insert(price);
        log.info("创建价格成功: priceId={}, name={}", price.getPriceId(), price.getName());
        return price;
    }

    /**
     * 更新价格
     */
    @Transactional(rollbackFor = Exception.class)
    public PriceEntity update(String priceId, PriceSaveDTO dto) {
        PriceEntity price = priceMapper.selectByPriceId(priceId);
        if (price == null) {
            throw new IllegalArgumentException("价格不存在");
        }

        price.setName(dto.getName());
        price.setProductId(dto.getSelectedProductId());
        price.setSelectedProductId(dto.getSelectedProductId());
        price.setSelectedVersionId(dto.getSelectedVersionId());
        price.setSelectedVersionName(dto.getSelectedVersionName());
        price.setSpecifications(dto.getSpecifications());
        price.setSpecificationsContent(dto.getSpecificationsContent());
        price.setSelectedVersionPrice(dto.getSelectedVersionPrice());
        if (dto.getShoppingCart() != null) {
            price.setShoppingCart(dto.getShoppingCart());
        }
        if (dto.getBuyNow() != null) {
            price.setBuyNow(dto.getBuyNow());
        }
        if (dto.getIndependentImage() != null) {
            price.setIndependentImage(dto.getIndependentImage());
        }
        price.setUserCoefficient(dto.getUserCoefficient());
        price.setRefundDays(dto.getRefundDays());
        price.setPaymentNotificationEmail(dto.getPaymentNotificationEmail());
        price.setParams(dto.getParams());
        price.setCopywriting(dto.getCopywriting());
        price.setCoverImage(dto.getCoverImage());
        price.setPreviewImages(dto.getPreviewImages());

        priceMapper.updateById(price);
        log.info("更新价格成功: priceId={}, name={}", priceId, price.getName());
        return price;
    }

    /**
     * 删除价格
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(String priceId) {
        PriceEntity price = priceMapper.selectByPriceId(priceId);
        if (price == null) {
            throw new IllegalArgumentException("价格不存在");
        }
        priceMapper.deleteByPriceId(priceId);
        log.info("删除价格成功: priceId={}", priceId);
    }

    /**
     * 批量删除价格
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteBatch(String priceIds) {
        List<String> ids = Arrays.asList(priceIds.split(","));
        int count = priceMapper.deleteBatchByPriceIds(ids);
        log.info("批量删除价格成功: ids={}, count={}", priceIds, count);
        return count;
    }

    /**
     * 更新状态（上架/下架）
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateState(String priceId, Integer state) {
        PriceEntity price = priceMapper.selectByPriceId(priceId);
        if (price == null) {
            throw new IllegalArgumentException("价格不存在");
        }
        if (state != PriceEntity.STATE_ONLINE && state != PriceEntity.STATE_OFFLINE) {
            throw new IllegalArgumentException("状态值无效");
        }
        priceMapper.updateState(priceId, state);
        log.info("更新价格状态成功: priceId={}, state={}", priceId, state);
    }

    /**
     * 批量更新状态
     */
    @Transactional(rollbackFor = Exception.class)
    public int updateStateBatch(String priceIds, Integer state) {
        List<String> ids = Arrays.asList(priceIds.split(","));
        int count = priceMapper.updateStateBatch(ids, state);
        log.info("批量更新价格状态成功: ids={}, state={}, count={}", priceIds, state, count);
        return count;
    }

    /**
     * 复制价格
     */
    @Transactional(rollbackFor = Exception.class)
    public PriceEntity copy(String priceId) {
        PriceEntity original = priceMapper.selectByPriceId(priceId);
        if (original == null) {
            throw new IllegalArgumentException("价格不存在");
        }

        PriceEntity copy = new PriceEntity();
        copy.setPriceId(generateId());
        copy.setName(original.getName() + "_副本");
        copy.setProductId(original.getProductId());
        copy.setSelectedProductId(original.getSelectedProductId());
        copy.setSelectedVersionId(original.getSelectedVersionId());
        copy.setSelectedVersionName(original.getSelectedVersionName());
        copy.setProductName(original.getProductName());
        copy.setVersionName(original.getVersionName());
        copy.setVersionId(original.getVersionId());
        copy.setSpecifications(original.getSpecifications());
        copy.setSpecificationsContent(original.getSpecificationsContent());
        copy.setSelectedVersionPrice(original.getSelectedVersionPrice());
        copy.setState(PriceEntity.STATE_OFFLINE);
        copy.setShoppingCart(original.getShoppingCart());
        copy.setBuyNow(original.getBuyNow());
        copy.setIndependentImage(original.getIndependentImage());
        copy.setUserCoefficient(original.getUserCoefficient());
        copy.setRefundDays(original.getRefundDays());
        copy.setPaymentNotificationEmail(original.getPaymentNotificationEmail());
        copy.setParams(original.getParams());
        copy.setCopywriting(original.getCopywriting());
        copy.setCoverImage(original.getCoverImage());
        copy.setPreviewImages(original.getPreviewImages());
        copy.setTenantId(original.getTenantId());
        copy.setDelFlag("0");

        priceMapper.insert(copy);
        log.info("复制价格成功: originalPriceId={}, newPriceId={}", priceId, copy.getPriceId());
        return copy;
    }

    /**
     * 生成ID（简化实现，实际项目中应使用雪花ID服务）
     */
    private String generateId() {
        return String.valueOf(System.currentTimeMillis()) + String.format("%04d", ID_RANDOM.nextInt(10000));
    }
}
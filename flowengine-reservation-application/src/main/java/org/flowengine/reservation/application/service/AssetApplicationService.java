package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvAsset;
import org.flowengine.reservation.domain.repository.FeRsvAssetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 资产 / 设备应用服务（轻量 CMDB）。
 * 20261007-chenweihua：报修受理时要判断设备是否在保、归属哪个部门、谁负责，
 * 这三件事都要求资产数据在手边，不能每次现查。
 *
 * <p><b>为什么不做折旧与盘点</b>：本表服务于报修维修场景，折旧、净值、盘点单
 * 属于财务资产管理的范畴，与本系统无关。塞进来只会让这张表被财务模块改字段，
 * 而改字段时正在跑报修流程。边界收在这里比日后拆表便宜。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AssetApplicationService {

    private final FeRsvAssetRepository assetRepository;

    /** 维保到期提醒的默认回看天数 */
    private static final int DEFAULT_WARRANTY_SCAN_DAYS = 30;
    /** 单次到期扫描的条数上限 */
    private static final int DEFAULT_WARRANTY_LIMIT = 200;
    /** 资产状态：在用 */
    private static final String STATUS_IN_USE = "0";
    /** 资产状态：报废。报废设备不该再派单，否则会派出一张永远修不好的工单 */
    private static final String STATUS_SCRAPPED = "2";

    /**
     * 批量查资产。
     *
     * <p>传 ids 逐条 select 会产生 N+1：报修工单详情要显示设备列表，
     * 一页 10 张工单就是 10 次往返。这里统一走一次 in 查询。
     *
     * @param ids 资产主键列表
     * @return 资产列表；入参为空时返回空列表而非 null
     */
    public List<FeRsvAsset> listByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return assetRepository.selectByIds(ids);
    }

    /** 按资产编号查（唯一） */
    public FeRsvAsset detailByNo(String assetNo) {
        return assetNo == null || assetNo.isBlank() ? null : assetRepository.selectByAssetNo(assetNo);
    }

    /** 按主键查 */
    public FeRsvAsset detail(Long id) {
        return id == null ? null : assetRepository.selectById(id);
    }

    /** 按分类路径前缀查（用 likeRight 前缀匹配，避免 %A% 让索引失效） */
    public List<FeRsvAsset> listByCategoryPrefix(String categoryPath) {
        if (categoryPath == null || categoryPath.isBlank()) {
            return List.of();
        }
        return assetRepository.listByCategoryPrefix(categoryPath);
    }

    /**
     * 扫维保即将到期的资产，供提醒任务用。
     *
     * @param days 回看天数，为空用默认 30
     * @return 即将到期（或已过期）的资产列表
     */
    public List<FeRsvAsset> scanWarrantyExpiring(Integer days) {
        int window = days == null || days <= 0 ? DEFAULT_WARRANTY_SCAN_DAYS : days;
        return assetRepository.listWarrantyExpiringBefore(LocalDateTime.now().plusDays(window), DEFAULT_WARRANTY_LIMIT);
    }

    /**
     * 受理报修前的资产校验。
     *
     * <p>不通过时抛异常而不是返回布尔：受理动作要么成功要么失败，
     * 返回 false 会让每个调用方各写一遍 if，而漏写一个就等于校验不存在。
     *
     * @param assetId 资产主键，可空（不针对具体设备的上门服务）
     * @return 资产；未指定设备返回 null
     */
    public FeRsvAsset requireDispatchable(Long assetId) {
        if (assetId == null) {
            return null;
        }
        FeRsvAsset asset = assetRepository.selectById(assetId);
        if (asset == null) {
            throw new ServiceException("设备不存在或已删除");
        }
        if (STATUS_SCRAPPED.equals(asset.getStatus())) {
            throw new ServiceException("设备已报废，不能派单：" + asset.getAssetName());
        }
        if (!STATUS_IN_USE.equals(asset.getStatus())) {
            throw new ServiceException("设备已停用，不能派单：" + asset.getAssetName());
        }
        return asset;
    }

    /** 查是否在保 */
    public boolean inWarranty(FeRsvAsset asset, LocalDateTime now) {
        return asset != null && !asset.outOfWarranty(now == null ? LocalDateTime.now() : now);
    }

    /**
     * 分页查资产。
     *
     * <p>分页参数在应用层夹逼到合法区间：页码 <1 归 1，页大小 <1 归 20、>200 归 200，
     * 避免前端传 0 或超大值时把整表拉进内存。
     *
     * @param pageNum      页码（从 1 开始）
     * @param pageSize     每页条数
     * @param categoryPath 分类路径前缀
     * @param deptId       归属部门
     * @param status       状态
     * @param keyword      编号/名称/型号模糊匹配
     */
    public PageResultVO<FeRsvAsset> page(Integer pageNum, Integer pageSize, String categoryPath, Long deptId,
                                         String status, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        PageResult<FeRsvAsset> result = assetRepository.selectPage(num, size, categoryPath, deptId, status, keyword);
        return PageResultVO.of(result.getRows(), result.getTotal(), num, size);
    }

    /**
     * 保存资产。
     *
     * <p>校验资产编号唯一：编号是报修单据与财务对账的连接键，
     * 重复编号会让「查这台设备的所有报修记录」返回串号的结果。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FeRsvAsset asset) {
        if (asset == null) {
            throw new ServiceException("资产不能为空");
        }
        if (asset.getAssetNo() == null || asset.getAssetNo().isBlank()) {
            throw new ServiceException("资产编号不能为空");
        }
        if (asset.getAssetName() == null || asset.getAssetName().isBlank()) {
            throw new ServiceException("资产名称不能为空");
        }
        if (assetRepository.existsByAssetNo(asset.getAssetNo(), asset.getId())) {
            throw new ServiceException("资产编号已存在：" + asset.getAssetNo());
        }
        if (asset.getId() == null) {
            return assetRepository.insert(asset);
        }
        assetRepository.update(asset);
        return asset.getId();
    }

    /** 逻辑删除资产 */
    public void delete(Long id) {
        if (id == null) {
            throw new ServiceException("资产主键不能为空");
        }
        assetRepository.deleteById(id);
    }
}

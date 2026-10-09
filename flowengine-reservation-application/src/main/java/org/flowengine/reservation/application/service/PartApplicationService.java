package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvPart;
import org.flowengine.reservation.domain.repository.FeRsvPartRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 配件 / 耗材应用服务。
 * 20261007-chenweihua：维修结果录入时选配件计费。
 *
 * <p><b>库存为什么用 -1 哨兵而不是加一个布尔列</b>：加 is_stock_managed 会让
 * 「是否管库存」有两个来源（布尔列与 stock 取值），配成 false 但 stock 有值时，
 * 两个来源给出的答案相反，而任何代码都说不清该信谁。单一来源才没有矛盾数据。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartApplicationService {

    private final FeRsvPartRepository partRepository;

    /** 不管理库存的哨兵值，与 DDL 的 DEFAULT -1 一致 */
    private static final int STOCK_UNMANAGED = -1;
    /** 单次扣减上限：一次领用上百件配件一定是录错了 */
    private static final int MAX_DEDUCT_COUNT = 999;

    /**
     * 批量查配件（计费汇总用）。
     *
     * @param ids 配件主键列表
     * @return 配件列表，入参为空返回空列表
     */
    public List<FeRsvPart> listByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return partRepository.selectByIds(ids);
    }

    /** 按编码查（唯一） */
    public FeRsvPart detailByCode(String code) {
        return code == null || code.isBlank() ? null : partRepository.selectByCode(code);
    }

    /** 按主键查 */
    public FeRsvPart detail(Long id) {
        return id == null ? null : partRepository.selectById(id);
    }

    /** 分页查配件（分页参数在应用层夹逼到合法区间） */
    public PageResultVO<FeRsvPart> page(Integer pageNum, Integer pageSize, String status, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        PageResult<FeRsvPart> result = partRepository.selectPage(num, size, status, keyword);
        return PageResultVO.of(result.getRows(), result.getTotal(), num, size);
    }

    /**
     * 扣减库存。
     *
     * <p>只认条件更新的影响行数：与时段库存同源的问题——先查库存再写回，
     * 两个维修单同时领同一批配件会都读到够，结果发出两倍。
     *
     * <p>不管理库存的配件直接放过：source=stock 之外的配件（采购、客户自带）
     * 本就没有仓库账，扣减它们只会因为 stock=-1 而永远失败。
     *
     * @param partId 配件主键
     * @param count  领用数量
     * @throws ServiceException 库存不足时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    public void deductStock(Long partId, int count) {
        if (partId == null) {
            throw new ServiceException("配件主键不能为空");
        }
        if (count <= 0) {
            throw new ServiceException("领用数量必须大于 0");
        }
        if (count > MAX_DEDUCT_COUNT) {
            throw new ServiceException("单次领用数量超出上限：" + MAX_DEDUCT_COUNT);
        }
        FeRsvPart part = partRepository.selectById(partId);
        if (part == null) {
            throw new ServiceException("配件不存在或已删除");
        }
        if (!part.stockManaged()) {
            return;
        }
        if (partRepository.decreaseStock(partId, count) == 0) {
            // 影响行数 0 只有两种可能：库存不足，或这期间被别人先扣走了。
            // 两种都意味着「这次领用发不出去」，报同一句话即可
            throw new ServiceException("配件库存不足：" + part.getName()
                    + "（现有 " + part.getStock() + "，需 " + count + "）");
        }
    }

    /**
     * 保存配件。
     *
     * <p>校验编码唯一与库存取值合法：stock 只能是不管理哨兵 -1 或非负库存量，
     * 负数里的其它值（如 -5）既不是「不管理」也没库存，是配错的中间态。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FeRsvPart part) {
        if (part == null) {
            throw new ServiceException("配件不能为空");
        }
        if (part.getCode() == null || part.getCode().isBlank()) {
            throw new ServiceException("配件编码不能为空");
        }
        if (part.getName() == null || part.getName().isBlank()) {
            throw new ServiceException("配件名称不能为空");
        }
        Integer stock = part.getStock();
        if (stock == null) {
            part.setStock(STOCK_UNMANAGED);
        } else if (stock < STOCK_UNMANAGED) {
            throw new ServiceException("库存只能是 " + STOCK_UNMANAGED + "（不管理）或非负数");
        }
        if (part.getPrice() == null) {
            part.setPrice(BigDecimal.ZERO);
        }
        if (partRepository.existsByCode(part.getCode(), part.getId())) {
            throw new ServiceException("配件编码已存在：" + part.getCode());
        }
        if (part.getId() == null) {
            return partRepository.insert(part);
        }
        partRepository.update(part);
        return part.getId();
    }

    /** 逻辑删除配件 */
    public void delete(Long id) {
        if (id == null) {
            throw new ServiceException("配件主键不能为空");
        }
        partRepository.deleteById(id);
    }
}

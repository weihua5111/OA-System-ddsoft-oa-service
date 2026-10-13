package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.portal.HomeCarousel;
import org.flowengine.workflow.domain.repository.HomeCarouselRepository;
import org.flowengine.workflow.infrastructure.portal.mapper.HomeCarouselMapper;
import org.flowengine.workflow.infrastructure.portal.persistence.HomeCarouselPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 首页轮播图仓储适配器实现（DDD Infrastructure 层）
 * 通过 HomeCarouselMapper 操作 fe_home_carousel 表。
 * <p>
 * 20261013-A0-2 lane A 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件一字不加不减——
 * {@code del_flag = 0}、{@code status = 1}、{@code ORDER BY sort_order} 全部留在 Mapper 里，
 * 避免同一条过滤口径出现两份实现后各自漂移。
 * <p>
 * 刻意不加 {@code @Primary}：本端口目前只有这一个实现，不需要用 @Primary 掩盖未来的多实现冲突。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class HomeCarouselRepositoryAdapter implements HomeCarouselRepository {

    private final HomeCarouselMapper homeCarouselMapper;

    @Override
    public HomeCarousel insert(HomeCarousel carousel) {
        HomeCarouselPO po = convertToPO(carousel);
        // 20261013-A0-2 Mapper#insert 会把 MP ASSIGN_ID 生成的主键回填到 po 上，
        // 转回领域模型后返回，调用方才能拿到新增记录的 id
        homeCarouselMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public int updateById(HomeCarousel carousel) {
        return homeCarouselMapper.updateById(convertToPO(carousel));
    }

    @Override
    public Optional<HomeCarousel> findById(Long id) {
        return Optional.ofNullable(convertToDomain(homeCarouselMapper.selectById(id)));
    }

    @Override
    public List<HomeCarousel> findActiveList() {
        return convertToDomainList(homeCarouselMapper.selectActiveList());
    }

    @Override
    public List<HomeCarousel> findAllList() {
        return convertToDomainList(homeCarouselMapper.selectAllList());
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private HomeCarousel convertToDomain(HomeCarouselPO po) {
        if (po == null) {
            return null;
        }
        HomeCarousel domain = new HomeCarousel();
        domain.setId(po.getId());
        domain.setTitle(po.getTitle());
        domain.setImageUrl(po.getImageUrl());
        domain.setLinkUrl(po.getLinkUrl());
        domain.setTarget(po.getTarget());
        domain.setSortOrder(po.getSortOrder());
        domain.setStatus(po.getStatus());
        domain.setRemark(po.getRemark());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private HomeCarouselPO convertToPO(HomeCarousel domain) {
        if (domain == null) {
            return null;
        }
        HomeCarouselPO po = new HomeCarouselPO();
        po.setId(domain.getId());
        po.setTitle(domain.getTitle());
        po.setImageUrl(domain.getImageUrl());
        po.setLinkUrl(domain.getLinkUrl());
        po.setTarget(domain.getTarget());
        po.setSortOrder(domain.getSortOrder());
        po.setStatus(domain.getStatus());
        po.setRemark(domain.getRemark());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }

    private List<HomeCarousel> convertToDomainList(List<HomeCarouselPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}

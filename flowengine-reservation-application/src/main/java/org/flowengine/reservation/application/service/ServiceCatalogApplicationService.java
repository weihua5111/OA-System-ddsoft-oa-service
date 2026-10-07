package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.api.vo.ServiceCatalogItemVO;
import org.flowengine.reservation.domain.entity.FeRsvService;
import org.flowengine.reservation.domain.repository.FeRsvServiceRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 服务目录应用服务。
 * 20261007-chenweihua：P2-29，A4 首页/广场的卡片墙数据源。
 *
 * <p><b>只返回已发布的服务</b>：草稿与已下架的服务不该出现在用户可见的广场里，
 * 否则运营改到一半的服务会被用户看到并预约。
 *
 * <p><b>刻意不返回九项环节开关</b>：卡片上不显示「要不要审批」，
 * 那是详情页与 runtime-config 的事。带上会让 20 张卡片带 20 份重复配置。
 */
@Service
@RequiredArgsConstructor
public class ServiceCatalogApplicationService {

    private final FeRsvServiceRepository serviceRepository;

    /**
     * 列服务目录。
     *
     * @param sceneId 场景主键，为空则不限
     * @param bizForm 业务形态，为空则不限
     * @param keyword 名称/编码模糊匹配，为空则不限
     * @return 目录项列表，按 sort 升序
     */
    public List<ServiceCatalogItemVO> list(Long sceneId, String bizForm, String keyword) {
        return serviceRepository.listPublished(sceneId, bizForm, keyword).stream()
                .map(this::toItem)
                .toList();
    }

    private ServiceCatalogItemVO toItem(FeRsvService service) {
        ServiceCatalogItemVO item = new ServiceCatalogItemVO();
        item.setServiceId(String.valueOf(service.getId()));
        item.setCode(service.getCode());
        item.setName(service.getName());
        item.setSubTitle(service.getSubTitle());
        item.setCover(service.getCover());
        item.setSummary(service.getSummary());
        item.setBizForm(service.getBizForm());
        item.setSceneId(service.getSceneId());
        item.setServiceType(service.getServiceType());
        item.setSlotModel(service.getSlotModel());
        item.setDurationMin(service.getDurationMin());
        item.setPlaceType(service.getPlaceType());
        item.setAddress(service.getAddress());
        item.setPayAmount(service.getPayAmount());
        // 与 runtime-config 的 needPay 保持同一条推导口径：
        // 两处若不一致，广场显示「免费」而详情页要求付款，用户会以为系统坏了
        item.setNeedPay(service.getPayAmount() != null && service.getPayAmount().signum() > 0);
        return item;
    }
}

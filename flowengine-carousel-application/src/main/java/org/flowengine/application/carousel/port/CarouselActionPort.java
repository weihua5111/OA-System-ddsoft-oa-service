package org.flowengine.application.carousel.port;

import org.flowengine.application.carousel.dto.CarouselAddDTO;
import org.flowengine.application.carousel.dto.CarouselImageAddDTO;
import org.flowengine.application.carousel.dto.CarouselImageUpdateDTO;
import org.flowengine.application.carousel.dto.CarouselUpdateDTO;

import java.util.List;
import java.util.Map;

/**
 * 门户轮播图 AI 原生执行层领域端口（PORTAL-CAROUSEL）。
 *
 * <p>传统 REST {@code CarouselController} 与 Action Gateway 扩展 {@code CarouselActionExtension}
 * 共用本端口，统一委派既有确定性应用服务 {@code CarouselApplicationService}：
 * 不复制查询/写入逻辑，不直写 Mapper/Repository。
 *
 * <p>写操作（COMMAND）在同事务写 {@code ai_outbox_event}；权限与租户由 Policy + 领域服务判定。
 */
public interface CarouselActionPort {

    /** 查询轮播图列表（QUERY，L0）：对应 GET /carousel/list。 */
    Map<String, Object> list(String name, Integer status);

    /** 查询轮播图详情（QUERY，L0）：对应 GET /carousel/detail/{id}。 */
    Map<String, Object> detail(Long id);

    /** 新建轮播图（COMMAND，L2）：对应 POST /carousel/add。 */
    Map<String, Object> create(CarouselAddDTO dto, String requestKey, boolean dryRun);

    /** 更新轮播图（COMMAND，L2）：对应 PUT /carousel/update。 */
    Map<String, Object> update(CarouselUpdateDTO dto, String requestKey, boolean dryRun);

    /** 删除轮播图（COMMAND，L4）：对应 DELETE /carousel/delete/{id}。 */
    Map<String, Object> delete(Long id, String requestKey, boolean dryRun);

    /** 更新轮播图状态（传统兼容入口，状态变更同源写事件）：对应 PUT /carousel/status。 */
    Map<String, Object> updateStatus(Long id, Integer status, String requestKey, boolean dryRun);

    /** 添加轮播图图片（COMMAND，L2）：对应 POST /carousel/image/add。 */
    Map<String, Object> addImage(CarouselImageAddDTO dto, String requestKey, boolean dryRun);

    /** 更新轮播图图片（COMMAND，L2）：对应 PUT /carousel/image/update。 */
    Map<String, Object> updateImage(CarouselImageUpdateDTO dto, String requestKey, boolean dryRun);

    /** 删除轮播图图片（COMMAND，L4）：对应 DELETE /carousel/image/delete/{id}。 */
    Map<String, Object> deleteImage(Long id, String requestKey, boolean dryRun);

    /** 批量更新图片排序（COMMAND，L2）：对应 PUT /carousel/image/sort。 */
    Map<String, Object> sortImages(Long carouselId, List<Long> imageIds, String requestKey, boolean dryRun);
}

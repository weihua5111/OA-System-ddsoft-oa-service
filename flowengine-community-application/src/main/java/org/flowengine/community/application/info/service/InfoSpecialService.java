package org.flowengine.community.application.info.service;

import org.flowengine.community.application.info.dto.InfoSpecialVO;
import org.flowengine.community.infrastructure.info.persistence.InfoSpecialPO;

import java.util.List;
import java.util.Map;

/**
 * 信息专题服务（专题维护 + 专题文章聚合）
 *
 * @author flowengine
 * @since JDK 25
 */
public interface InfoSpecialService {

    /**
     * 专题分页列表（管理端，含停用；按 sort 排序）
     *
     * @return {list, total, pageNo, pageSize}
     */
    Map<String, Object> page(int pageNo, int pageSize);

    /**
     * 门户可见专题列表（仅启用且显示的）
     */
    List<InfoSpecialVO> listVisible();

    /**
     * 专题详情
     */
    InfoSpecialVO detail(Long id);

    /**
     * 保存专题（无ID新增，有ID更新）
     */
    Long save(InfoSpecialPO po);

    /**
     * 删除专题（软删除，文章不受影响）
     */
    void delete(Long id);

    /**
     * 启停用专题（管理端）
     */
    void setStatus(Long id, String status);
}
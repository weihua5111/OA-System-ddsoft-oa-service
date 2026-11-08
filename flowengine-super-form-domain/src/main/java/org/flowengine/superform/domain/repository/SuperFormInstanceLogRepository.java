package org.flowengine.superform.domain.repository;

import org.flowengine.superform.domain.model.entity.SuperFormInstanceLog;

import java.util.List;

/**
 * 超级表单实例操作日志仓储接口（DDD Domain 层）
 * <p>
 * 20261108-chenweihua：新增操作日志仓储接口。
 */
public interface SuperFormInstanceLogRepository {

    /** 按实例ID分页查询日志（倒序） */
    List<SuperFormInstanceLog> selectPageByInstanceId(int offset, int limit, Long instanceId);

    /** 按实例ID统计日志条数 */
    long countByInstanceId(Long instanceId);

    /** 新增 */
    int insert(SuperFormInstanceLog entity);
}

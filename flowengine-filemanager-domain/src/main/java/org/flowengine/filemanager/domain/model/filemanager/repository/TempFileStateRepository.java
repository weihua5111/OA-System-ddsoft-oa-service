package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.TempFileRef;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 临时态文件仓储接口（domain 端口）。
 *
 * <p>application 层通过该端口维护统一上传入口的 temp 生命周期，
 * 不直接依赖 infrastructure 的 Mapper / PO。</p>
 */
public interface TempFileStateRepository {

    /** 标记为临时态 */
    void markTemp(Long fileId);

    /** 业务登记成功后置回常态，返回更新行数（两种 href 写法都尝试） */
    int markReferenced(String hrefA, String hrefB);

    /** 查询超过保留期的临时态文件（按 id 升序，限量） */
    List<TempFileRef> selectExpired(LocalDateTime before, int limit);

    /** 删除台账行 */
    void deleteById(Long id);
}

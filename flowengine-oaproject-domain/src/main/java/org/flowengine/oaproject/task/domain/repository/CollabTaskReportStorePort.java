package org.flowengine.oaproject.task.domain.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import org.flowengine.oaproject.task.domain.model.CollabTaskReport;

/**
 * CollabTaskReport 仓储端口。
 *
 * <p>方法签名与 Mapper 等价，application 只换依赖类型、不改查询逻辑。
 * 方法集为 application 实际调用到的子集，按需扩展。
 */
public interface CollabTaskReportStorePort {

    /** 创建持久化对象实例，使 application 不必直接构造 PO。 */
    CollabTaskReport create();

    CollabTaskReport selectById(Serializable id);

    List<CollabTaskReport> selectList(Wrapper<CollabTaskReport> queryWrapper);

    long selectCount(Wrapper<CollabTaskReport> queryWrapper);

    int insert(CollabTaskReport entity);

    int updateById(CollabTaskReport entity);

    int update(CollabTaskReport entity, Wrapper<CollabTaskReport> updateWrapper);

    int deleteById(Serializable id);
}

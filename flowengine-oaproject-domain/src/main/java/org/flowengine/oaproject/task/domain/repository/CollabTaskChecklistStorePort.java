package org.flowengine.oaproject.task.domain.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import org.flowengine.oaproject.task.domain.model.CollabTaskChecklist;

/**
 * CollabTaskChecklist 仓储端口。
 *
 * <p>方法签名与 Mapper 等价，application 只换依赖类型、不改查询逻辑。
 * 方法集为 application 实际调用到的子集，按需扩展。
 */
public interface CollabTaskChecklistStorePort {

    /** 创建持久化对象实例，使 application 不必直接构造 PO。 */
    CollabTaskChecklist create();

    CollabTaskChecklist selectById(Serializable id);

    List<CollabTaskChecklist> selectList(Wrapper<CollabTaskChecklist> queryWrapper);

    int insert(CollabTaskChecklist entity);

    int updateById(CollabTaskChecklist entity);

    int update(CollabTaskChecklist entity, Wrapper<CollabTaskChecklist> updateWrapper);

    int deleteById(Serializable id);
}

package org.flowengine.oaproject.task.domain.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import java.io.Serializable;
import java.util.List;
import org.flowengine.oaproject.task.domain.model.CollabTaskNotify;

/**
 * CollabTaskNotify 仓储端口。
 *
 * <p>方法签名与 Mapper 等价，application 只换依赖类型、不改查询逻辑。
 * 方法集为 application 实际调用到的子集，按需扩展。
 */
public interface CollabTaskNotifyStorePort {

    /** 创建持久化对象实例，使 application 不必直接构造 PO。 */
    CollabTaskNotify create();

    CollabTaskNotify selectById(Serializable id);

    List<CollabTaskNotify> selectList(Wrapper<CollabTaskNotify> queryWrapper);

    <E extends IPage<CollabTaskNotify>> E selectPage(E page, Wrapper<CollabTaskNotify> queryWrapper);

    int insert(CollabTaskNotify entity);

    int updateById(CollabTaskNotify entity);
}

package org.flowengine.oaproject.task.domain.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import org.flowengine.oaproject.task.domain.model.CollabTaskComment;

/**
 * CollabTaskComment 仓储端口。
 *
 * <p>方法签名与 Mapper 等价，application 只换依赖类型、不改查询逻辑。
 * 方法集为 application 实际调用到的子集，按需扩展。
 */
public interface CollabTaskCommentStorePort {

    /** 创建持久化对象实例，使 application 不必直接构造 PO。 */
    CollabTaskComment create();

    CollabTaskComment selectById(Serializable id);

    List<CollabTaskComment> selectList(Wrapper<CollabTaskComment> queryWrapper);

    int insert(CollabTaskComment entity);

    int updateById(CollabTaskComment entity);

    int deleteById(Serializable id);

    int deleteBatchIds(Collection<?> idList);
}

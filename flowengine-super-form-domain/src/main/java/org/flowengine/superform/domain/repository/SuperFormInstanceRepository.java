package org.flowengine.superform.domain.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.superform.domain.model.entity.SuperFormInstance;

import java.util.List;

/**
 * 超级表单实例仓储接口（DDD Domain 层）
 * <p>
 * 20261108-chenweihua：新增超级表单实例仓储接口。
 */
public interface SuperFormInstanceRepository {

    /**
     * 分页查询（按配置ID过滤 + 标题模糊匹配 + 业务键集合过滤）
     *
     * @param instanceIds 限定实例ID集合（用于「分享给我的」范围）；为空表示不按实例范围过滤
     */
    IPage<SuperFormInstance> selectPage(IPage<SuperFormInstance> page, Long configId, String title,
                                        List<String> bizKeys, List<Long> instanceIds);

    /** 根据ID查询 */
    SuperFormInstance selectById(Long id);

    /** 批量根据ID查询 */
    List<SuperFormInstance> selectByIds(List<Long> ids);

    /** 新增 */
    int insert(SuperFormInstance entity);

    /** 更新 */
    int updateById(SuperFormInstance entity);

    /** 批量逻辑删除 */
    int deleteByIds(List<Long> ids);
}

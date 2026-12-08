package org.flowengine.form.domain.repository.formmarket;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import org.flowengine.form.domain.model.aggregate.OnlineFormCategory;

import java.util.List;

/**
 * 在线表单分类持久化端口。
 *
 * <p>签名与 BaseMapper 保持一致，使应用层能在不改查询逻辑的前提下
 * 只依赖领域端口；MyBatis 细节留在 infrastructure 适配器内。</p>
 */
public interface OnlineFormCategoryStorePort {

    List<OnlineFormCategory> selectList(Wrapper<OnlineFormCategory> wrapper);
}

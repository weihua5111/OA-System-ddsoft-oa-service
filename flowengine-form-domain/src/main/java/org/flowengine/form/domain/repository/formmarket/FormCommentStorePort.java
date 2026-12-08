package org.flowengine.form.domain.repository.formmarket;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.form.domain.model.aggregate.FormComment;

/**
 * 表单评论持久化端口。
 *
 * <p>签名与 BaseMapper 保持一致，使应用层能在不改查询逻辑的前提下
 * 只依赖领域端口；MyBatis 细节留在 infrastructure 适配器内。</p>
 */
public interface FormCommentStorePort {

    Page<FormComment> selectPage(Page<FormComment> page, Wrapper<FormComment> wrapper);

    int insert(FormComment entity);
}

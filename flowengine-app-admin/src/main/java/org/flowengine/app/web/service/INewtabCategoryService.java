package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.NewtabCategoryBo;
import org.flowengine.app.web.domain.entity.NewtabCategory;
import org.flowengine.app.web.domain.vo.NewtabCategoryVo;
import com.baomidou.mybatisplus.spring.service.IService;
import java.util.List;

/**
 * 新标签页分类Service接口
 */
public interface INewtabCategoryService extends IService<NewtabCategory> {

    Long createCategory(NewtabCategoryBo bo);
    boolean updateCategory(NewtabCategoryBo bo);
    boolean deleteCategory(Long id);
    NewtabCategoryVo getCategoryById(Long id);
    List<NewtabCategoryVo> queryPage(NewtabCategoryBo bo);
    List<NewtabCategoryVo> queryList();
    List<NewtabCategoryVo> getTreeList();
    boolean updateSort(List<Long> categoryIds);
}

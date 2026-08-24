package org.flowengine.service.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.IService;
import org.flowengine.service.domain.bo.WorkSpecialBo;
import org.flowengine.service.domain.entity.WorkSpecial;

import java.util.List;

/**
 * 办事专题Service接口
 */
public interface IWorkSpecialService extends IService<WorkSpecial> {

    /**
     * 分页查询办事专题
     */
    IPage<WorkSpecial> queryPageList(WorkSpecialBo bo);

    /**
     * 查询办事专题详情
     */
    WorkSpecial queryById(Long id);

    /**
     * 新增办事专题
     */
    Boolean insertByBo(WorkSpecialBo bo);

    /**
     * 修改办事专题
     */
    Boolean updateByBo(WorkSpecialBo bo);

    /**
     * 删除办事专题
     */
    Boolean deleteById(Long id);

    /**
     * 批量删除办事专题
     */
    Boolean deleteByIds(List<Long> ids);

    /**
     * 系统授权
     */
    Boolean systemAuthorization(Long id, Long menuId, String menuName);
}

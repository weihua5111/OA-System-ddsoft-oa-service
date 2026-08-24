package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.im.po.ImAutoWelcomePO;

/**
 * ImAutoWelcomeMapper - Auto Welcome Message Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface ImAutoWelcomeMapper extends BaseMapper<ImAutoWelcomePO> {

    /**
     * Select enabled welcome messages by trigger type
     */
    IPage<ImAutoWelcomePO> selectEnabledByTriggerType(Page<ImAutoWelcomePO> page, @Param("triggerType") String triggerType);

    /**
     * Select all enabled welcome messages
     */
    IPage<ImAutoWelcomePO> selectAllEnabled(Page<ImAutoWelcomePO> page);
}

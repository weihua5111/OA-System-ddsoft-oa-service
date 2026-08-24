package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.admin.domain.model.business.entity.ImSettingsCorner;
import org.apache.ibatis.annotations.Mapper;

/** IM设置-左上角自定义 Mapper（逻辑删除由 @TableLogic 自动处理） */
@Mapper
public interface ImSettingsCornerMapper extends BaseMapper<ImSettingsCorner> {
}

package org.flowengine.ebook.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.ebook.infrastructure.persistence.po.EbookPO;

/**
 * 电子书 Mapper
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Mapper
public interface EbookMapper extends BaseMapper<EbookPO> {
}
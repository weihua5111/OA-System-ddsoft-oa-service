package org.flowengine.common.translation.core.impl;

import org.apache.commons.lang3.StringUtils;
import org.flowengine.common.translation.annotation.TranslationType;
import org.flowengine.common.translation.constant.TransConstant;
import org.flowengine.common.translation.core.TranslationInterface;
import org.flowengine.common.core.service.DictService;
import org.springframework.beans.factory.ObjectProvider;

/**
 * 字典翻译实现
 *
 * @author 陈伟华
 */
@TranslationType(type = TransConstant.DICT_TYPE_TO_LABEL)
public class DictTypeTranslationImpl implements TranslationInterface<String> {

    private final ObjectProvider<DictService> dictServiceProvider;

    public DictTypeTranslationImpl(ObjectProvider<DictService> dictServiceProvider) {
        this.dictServiceProvider = dictServiceProvider;
    }

    @Override
    public String translation(Object key, String other) {
        if (key instanceof String dictValue && StringUtils.isNotBlank(other)) {
            DictService dictService = dictServiceProvider.getIfAvailable();
            if (dictService != null) {
                return dictService.getDictLabel(other, dictValue);
            }
        }
        return null;
    }
}

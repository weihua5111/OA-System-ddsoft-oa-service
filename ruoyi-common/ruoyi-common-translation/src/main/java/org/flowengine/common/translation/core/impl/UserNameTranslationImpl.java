package org.flowengine.common.translation.core.impl;

import cn.hutool.core.convert.Convert;
import org.flowengine.common.core.service.UserService;
import org.flowengine.common.translation.annotation.TranslationType;
import org.flowengine.common.translation.constant.TransConstant;
import org.flowengine.common.translation.core.TranslationInterface;
import lombok.AllArgsConstructor;

/**
 * 用户名翻译实现
 *
 * @author 陈伟华
 */
@AllArgsConstructor
@TranslationType(type = TransConstant.USER_ID_TO_NAME)
public class UserNameTranslationImpl implements TranslationInterface<String> {

    private final UserService userService;

    @Override
    public String translation(Object key, String other) {
        return userService.selectUserNameById(Convert.toLong(key));
    }
}

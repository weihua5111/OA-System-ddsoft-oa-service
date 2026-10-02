package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.entity.SysDictDataEntity;
import org.flowengine.admin.infrastructure.mapper.SysDictMapper;
import org.flowengine.common.core.domain.R;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 字典数据公共查询控制器
 * 路径：/admin/dict/data/type/
 * 承载 business-setting.vue 的 getSubclassListValue（表单分类/栏目分类等下拉数据）
 * 20261002-补齐：原 404 接口，复用 SysDictMapper.selectDictDataByType 真实查库
 *
 * @author ChenWeihua
 */
@Slf4j
@RestController("feDictDataPublicController")
@RequiredArgsConstructor
@Tag(name = "字典数据公共查询", description = "字典数据查询接口")
public class DictDataPublicController {

    private final SysDictMapper sysDictMapper;

    /**
     * 根据字典类型查询字典数据列表
     * 前端 expected：[{id: dict_code, name: dict_label, code: dict_value}]
     */
    @SaCheckLogin
    @GetMapping("/admin/dict/data/type/")
    @Operation(summary = "按字典类型查询字典数据")
    public R<List<Map<String, Object>>> listByType(@RequestParam("value") String value) {
        if (!StringUtils.hasText(value)) {
            return R.ok(new ArrayList<>());
        }
        List<SysDictDataEntity> list = sysDictMapper.selectDictDataByType(value);
        List<Map<String, Object>> result = new ArrayList<>();
        if (list != null) {
            for (SysDictDataEntity d : list) {
                Map<String, Object> item = new HashMap<>();
                item.put("id", d.getDictCode());
                item.put("name", d.getDictLabel());
                item.put("code", d.getDictValue());
                result.add(item);
            }
        }
        return R.ok(result);
    }
}
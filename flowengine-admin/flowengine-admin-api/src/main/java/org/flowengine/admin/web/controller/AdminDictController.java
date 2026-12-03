package org.flowengine.admin.web.controller;

import cn.hutool.core.util.ObjectUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.vo.SysDictDataVo;
import org.flowengine.system.service.ISysDictTypeService;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 字典数据接口（兼容前端 /admin/api/dict/* 路径）
 *
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/api/dict")
@Tag(name = "字典接口", description = "字典数据相关接口")
@SaCheckLogin
public class AdminDictController {

    private final ISysDictTypeService dictTypeService;

    /**
     * 获取字典子项列表
     *
     * @param dictType 字典类型（前端传入参数名为 value）
     */
    @GetMapping("/getSubclassListValue")
    @Operation(summary = "获取字典子项列表", description = "根据字典类型获取字典数据列表")
    public R<List<SysDictDataVo>> getSubclassListValue(@RequestParam("value") String dictType) {
        List<SysDictDataVo> data = dictTypeService.selectDictDataByType(dictType);
        if (ObjectUtil.isNull(data)) {
            data = new ArrayList<>();
        }
        return R.ok(data);
    }

    /**
     * 获取字典数据列表（兼容路径）
     *
     * @param dictType 字典类型
     */
    @GetMapping("/list")
    @Operation(summary = "获取字典数据列表", description = "根据字典类型获取字典数据列表")
    public R<List<SysDictDataVo>> list(@RequestParam(required = false) String dictType) {
        if (dictType == null || dictType.isEmpty()) {
            return R.ok(new ArrayList<>());
        }
        List<SysDictDataVo> data = dictTypeService.selectDictDataByType(dictType);
        if (ObjectUtil.isNull(data)) {
            data = new ArrayList<>();
        }
        return R.ok(data);
    }
}
